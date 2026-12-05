package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.models.NotebookPaper;
import org.dustyroom.notes.be.models.Paper;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Table;

import static org.dustyroom.notes.be.persistence.SqliteQuery.transactional;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.excluded;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.jooq.impl.DSL.val;

@RequiredArgsConstructor
final class PaperRepository {
    private static final Table<?> IMPORTS = table(name("imports"));
    private static final Table<?> NOTEBOOK_PAPER = table(name("notebook_paper"));
    private static final Table<?> PAPER = table(name("paper"));
    private static final Field<String> HASH = field(name("sha256"), String.class);
    private static final Field<String> DOCUMENT = field(name("document"), String.class);
    private static final Field<Integer> PAGE = field(name("page"), Integer.class);
    private static final Field<String> PRESET = field(name("preset"), String.class);
    private final SqliteDatabase database;

    UUID findImport(String hash) throws SQLException, IOException {
        return database.readOnly(sql -> sql.select(DOCUMENT)
                .from(IMPORTS)
                .where(HASH.eq(hash))
                .fetchOptional(DOCUMENT)
                .map(UUID::fromString)
                .orElse(null));
    }

    UUID identify(String hash) throws SQLException, IOException {
        return database.query(transactional(sql -> {
            sql.insertInto(IMPORTS, HASH, DOCUMENT)
               .values(hash, UUID.randomUUID().toString())
               .onConflictDoNothing()
               .execute();
            String document = sql.select(DOCUMENT)
                                 .from(IMPORTS)
                                 .where(HASH.eq(hash))
                                 .fetchSingle(DOCUMENT);
            return UUID.fromString(document);
        }));
    }

    NotebookPaper load(UUID id) throws SQLException, IOException {
        return database.query(transactional(sql -> read(sql, id, true)));
    }

    NotebookPaper loadLegacy(UUID id) throws SQLException, IOException {
        return database.readOnly(transactional(sql -> read(sql, id, SqliteSchema.userVersion(sql) >= 2)));
    }

    private static NotebookPaper read(DSLContext sql, UUID id, boolean hasDefault) {
        String document = id.toString();
        Paper defaultPaper = Paper.PLAIN;
        if (hasDefault) {
            defaultPaper = sql.select(PRESET)
                              .from(NOTEBOOK_PAPER)
                              .where(DOCUMENT.eq(document))
                              .fetchOptional(PRESET)
                              .map(Paper::valueOf)
                              .orElse(Paper.PLAIN);
        }
        // The v1 primary key allowed NULL pages. JDBC read those as page zero.
        Map<Integer, Paper> pages = new HashMap<>();
        sql.select(coalesce(PAGE, 0), PRESET)
           .from(PAPER)
           .where(DOCUMENT.eq(document))
           .fetch()
           .forEach(row -> pages.put(row.value1(), Paper.valueOf(row.value2())));
        return new NotebookPaper(defaultPaper, pages);
    }

    void set(UUID id, int page, Paper preset) throws SQLException, IOException {
        database.transaction(sql -> sql.insertInto(PAPER, DOCUMENT, PAGE, PRESET)
                .values(id.toString(), page, preset.name())
                .onConflict(DOCUMENT, PAGE)
                .doUpdate()
                .set(PRESET, excluded(PRESET))
                .execute());
    }

    void applyToNotebook(UUID id, Paper preset) throws SQLException, IOException {
        String document = id.toString();
        database.transaction(sql -> {
            sql.insertInto(NOTEBOOK_PAPER, DOCUMENT, PRESET)
               .values(document, preset.name())
               .onConflict(DOCUMENT)
               .doUpdate()
               .set(PRESET, excluded(PRESET))
               .execute();
            sql.deleteFrom(PAPER)
               .where(DOCUMENT.eq(document))
               .execute();
        });
    }

    void copy(UUID original, UUID copy) throws SQLException, IOException {
        String source = original.toString();
        Field<String> target = val(copy.toString());
        database.transaction(sql -> {
            sql.insertInto(NOTEBOOK_PAPER, DOCUMENT, PRESET)
               .select(sql.select(target, PRESET).from(NOTEBOOK_PAPER).where(DOCUMENT.eq(source)))
               .execute();
            sql.insertInto(PAPER, DOCUMENT, PAGE, PRESET)
               .select(sql.select(target, PAGE, PRESET).from(PAPER).where(DOCUMENT.eq(source)))
               .execute();
        });
    }

    void forget(UUID id) throws SQLException, IOException {
        String document = id.toString();
        database.transaction(sql -> {
            sql.deleteFrom(PAPER).where(DOCUMENT.eq(document)).execute();
            sql.deleteFrom(NOTEBOOK_PAPER).where(DOCUMENT.eq(document)).execute();
        });
    }

    static void clear(DSLContext sql, String schema) {
        SqliteSchema.clearExisting(sql, schema, IMPORTS, PAPER, NOTEBOOK_PAPER);
    }

    void forgetAttached(DSLContext sql, UUID id) {
        String document = id.toString();
        for (Table<?> source : List.of(IMPORTS, PAPER, NOTEBOOK_PAPER)) {
            Table<?> attached = table(name(SqliteDatabase.ATTACHED, source.getName()));
            sql.deleteFrom(attached).where(DOCUMENT.eq(document)).execute();
        }
    }
}
