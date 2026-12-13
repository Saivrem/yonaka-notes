package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record4;
import org.jooq.Table;

import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.excluded;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.greatest;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.table;
import static org.jooq.impl.DSL.trueCondition;
import static org.jooq.impl.DSL.val;

@RequiredArgsConstructor
final class RecentRepository {
    private static final Table<?> RECENT = table(name("recent"));
    private static final Table<?> POSITIONS = table(name("notebook_position"));
    private static final Field<String> PATH = field(name("path"), String.class);
    private static final Field<String> ID = field(name("uuid"), String.class);
    private static final Field<byte[]> COVER = field(name("cover"), byte[].class);
    private static final Field<Long> OPENED = field(name("opened"), Long.class);
    private static final Field<Integer> PAGE = field(name("page_index"), Integer.class);

    private final SqliteDatabase database;

    int savedPage(UUID id) throws SQLException, IOException {
        return database.query(sql -> sql.select(PAGE)
                .from(POSITIONS)
                .where(ID.eq(id.toString()))
                .fetchOptional(PAGE)
                .orElse(0));
    }

    void savePage(UUID id, int index) throws SQLException, IOException {
        database.transaction(sql -> sql.insertInto(POSITIONS, ID, PAGE)
                .values(id.toString(), index)
                .onConflict(ID).doUpdate()
                .set(PAGE, excluded(PAGE))
                .execute());
    }

    void remember(Path path, UUID id, byte[] cover, boolean opened, List<String> aliases) throws SQLException, IOException {
        // Compute the next position inside the INSERT so concurrent opens have distinct timestamps.
        Field<Long> next = select(max(OPENED).plus(1L)).from(RECENT).asField();
        Field<Long> timestamp = greatest(val(System.currentTimeMillis()), coalesce(next, 0L));
        database.transaction(sql -> {
            sql.insertInto(RECENT, PATH, ID, COVER, OPENED)
                    .values(val(path.toString()), val(id.toString()), val(cover), timestamp)
                    .onConflict(PATH).doUpdate()
                    .set(ID, excluded(ID))
                    .set(COVER, excluded(COVER))
                    .set(OPENED, opened ? excluded(OPENED) : OPENED)
                    .execute();
            if (!aliases.isEmpty()) {
                sql.update(RECENT).set(COVER, cover)
                        .where(ID.eq(id.toString())).and(PATH.in(aliases))
                        .execute();
            }
        });
    }

    void hide(RecentNotebook entry, int hidden) throws SQLException, IOException {
        database.transaction(sql -> sql.update(RECENT).set(OPENED, (long) hidden)
                .where(PATH.eq(entry.getPath().toString())).and(ID.eq(entry.getId().toString()))
                .execute());
    }

    boolean remove(DSLContext sql, RecentNotebook entry) {
        return sql.deleteFrom(RECENT)
                .where(PATH.eq(entry.getPath().toString())).and(ID.eq(entry.getId().toString()))
                .execute() == 1;
    }

    List<Path> copies(DSLContext sql, UUID id) {
        return sql.select(PATH).from(RECENT).where(ID.eq(id.toString()))
                .fetch(row -> Path.of(row.value1()));
    }

    void forgetPosition(DSLContext sql, UUID id) {
        sql.deleteFrom(POSITIONS).where(ID.eq(id.toString())).execute();
    }

    static void clear(DSLContext sql, String schema) {
        SqliteSchema.clearExisting(sql, schema, RECENT, POSITIONS);
    }

    boolean discover(Path file, UUID id, byte[] cover) throws SQLException, IOException {
        return database.query(sql -> sql.insertInto(RECENT, PATH, ID, COVER, OPENED)
                .values(file.toString(), id.toString(), cover, 0L)
                .onConflict(PATH).doNothing()
                .execute() == 1);
    }

    List<String> orderedPaths(boolean includeDiscoveries) throws SQLException, IOException {
        return database.query(sql -> sql.select(PATH).from(RECENT)
                .where(includeDiscoveries ? trueCondition() : OPENED.gt(0L))
                .orderBy(OPENED.desc(), PATH)
                .fetch(PATH));
    }

    Map<String, IndexedNotebook> entries(List<String> paths) throws SQLException, IOException {
        return database.query(sql -> sql.select(PATH, ID, COVER, OPENED).from(RECENT)
                .where(PATH.in(paths))
                .fetchMap(PATH, RecentRepository::indexed));
    }

    IndexedNotebook find(Path path) throws SQLException, IOException {
        return database.query(sql -> sql.select(PATH, ID, COVER, OPENED).from(RECENT)
                .where(PATH.eq(path.toString()))
                .fetchOne(RecentRepository::indexed));
    }

    boolean replace(IndexedNotebook previous, UUID id, byte[] cover) throws SQLException, IOException {
        return database.query(sql -> sql.update(RECENT)
                .set(ID, id.toString())
                .set(COVER, cover)
                .set(OPENED, greatest(OPENED, val(0L)))
                .where(PATH.eq(previous.getPath().toString()))
                .and(ID.eq(previous.getId()))
                .and(OPENED.eq(previous.getOpened()))
                .and(COVER.eq(previous.getCover()))
                .execute() == 1);
    }

    private static IndexedNotebook indexed(Record4<String, String, byte[], Long> row) {
        return new IndexedNotebook(Path.of(row.value1()), row.value2(), row.value3(), row.value4());
    }
}
