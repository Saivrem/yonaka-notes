package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import org.dustyroom.notes.be.utils.SqliteUtils;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Table;
import org.jooq.exception.DataAccessException;
import org.jooq.impl.DSL;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.table;

enum SqliteSchema {
    HOME(Map.of(1, "/db/home/001-home.sql")),
    PAPER(Map.of(2, "/db/paper/002-paper.sql"));

    private final NavigableMap<Integer, String> migrations;

    SqliteSchema(Map<Integer, String> migrations) {
        this.migrations = new TreeMap<>(migrations);
    }

    static int userVersion(DSLContext sql) throws IOException {
        return sql.fetchSingle(script("/db/sqlite/user-version.sql")).get(0, Integer.class);
    }

    static void clearExisting(DSLContext sql, String schema, Table<?>... tables) {
        Field<String> tableName = field(DSL.name("name"), String.class);
        Set<String> existing = sql.select(tableName)
                                  .from(table(DSL.name(schema, "sqlite_schema")))
                                  .where(field(DSL.name("type"), String.class).eq("table"))
                                  .fetchSet(tableName);
        for (Table<?> candidate : tables) {
            if (existing.contains(candidate.getName())) {
                sql.deleteFrom(table(DSL.name(schema, candidate.getName()))).execute();
            }
        }
    }

    void migrate(Connection connection) throws SQLException, IOException {
        DSLContext sql = SqliteUtils.context(connection);
        if (userVersion(sql) >= migrations.lastKey()) {
            return;
        }

        // Recheck after acquiring the write lock: another opener may have upgraded the file.
        sql.execute(script("/db/sqlite/begin-immediate.sql"));
        try {
            int current = userVersion(sql);
            if (current < 0) {
                throw new SQLException("Unsupported SQLite schema version " + current);
            }
            try (Statement statement = connection.createStatement()) {
                for (String migration : migrations.tailMap(current, false).values()) {
                    // Xerial executes the whole migration, including compound trigger bodies.
                    statement.executeUpdate(script(migration));
                }
            }
            sql.commit().execute();
        } catch (SQLException | IOException | RuntimeException | Error failure) {
            try {
                sql.rollback().execute();
            } catch (DataAccessException rollbackFailure) {
                failure.addSuppressed(rollbackFailure);
            }
            throw failure;
        }
    }

    static String script(String path) throws IOException {
        try (InputStream input = SqliteSchema.class.getResourceAsStream(path)) {
            if (input == null) {
                throw new IOException("Missing SQLite resource " + path);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
