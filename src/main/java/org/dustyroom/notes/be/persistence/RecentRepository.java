package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jooq.Field;
import org.jooq.Table;

import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.excluded;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.greatest;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.table;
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

    void remember(Path path, UUID id, byte[] cover, boolean opened) throws SQLException, IOException {
        // Compute the next position inside the INSERT so concurrent opens have distinct timestamps.
        Field<Long> next = select(max(OPENED).plus(1L)).from(RECENT).asField();
        Field<Long> timestamp = greatest(val(System.currentTimeMillis()), coalesce(next, 0L));
        database.transaction(sql -> sql.insertInto(RECENT, PATH, ID, COVER, OPENED)
                .values(val(path.toString()), val(id.toString()), val(cover), timestamp)
                .onConflict(PATH).doUpdate()
                .set(ID, excluded(ID))
                .set(COVER, excluded(COVER))
                .set(OPENED, opened ? excluded(OPENED) : OPENED)
                .execute());
    }
}
