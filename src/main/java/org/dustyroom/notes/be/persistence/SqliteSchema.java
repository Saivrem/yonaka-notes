package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

enum SqliteSchema {
    HOME(Map.of(1, "/db/home/001-home.sql")),
    PAPER(Map.of(2, "/db/paper/002-paper.sql"));

    private final NavigableMap<Integer, String> migrations;

    SqliteSchema(Map<Integer, String> migrations) {
        this.migrations = new TreeMap<>(migrations);
    }

    static int userVersion(Connection connection) throws SQLException {
        try (Statement sql = connection.createStatement();
             ResultSet row = sql.executeQuery("PRAGMA user_version")) {
            row.next();
            return row.getInt(1);
        }
    }

    void migrate(Connection connection) throws SQLException, IOException {
        if (userVersion(connection) >= migrations.lastKey()) {
            return;
        }

        try (Statement sql = connection.createStatement()) {
            // Recheck after acquiring the write lock: another opener may have upgraded the file.
            sql.execute("BEGIN IMMEDIATE");
            try {
                int current = userVersion(connection);
                if (current < 0) {
                    throw new SQLException("Unsupported SQLite schema version " + current);
                }
                for (String migration : migrations.tailMap(current, false).values()) {
                    executeScript(sql, migration);
                }
                sql.execute("COMMIT");
            } catch (SQLException | IOException | RuntimeException | Error failure) {
                try {
                    sql.execute("ROLLBACK");
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
    }

    private static void executeScript(Statement sql, String migration) throws IOException, SQLException {
        try (InputStream input = SqliteSchema.class.getResourceAsStream(migration)) {
            if (input == null) {
                throw new IOException("Missing SQLite migration " + migration);
            }
            // Xerial executes the complete script, including compound trigger bodies.
            sql.executeUpdate(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
    }
}
