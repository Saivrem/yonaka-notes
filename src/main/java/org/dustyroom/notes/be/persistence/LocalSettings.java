package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import org.dustyroom.notes.be.utils.SqliteUtils;

public final class LocalSettings {
    private LocalSettings() {}

    public static void reset(Path paper, Preferences settings) throws IOException, BackingStoreException {
        Path recent = RecentNotebooks.databaseBeside(paper);
        Map<String, String> previous = new HashMap<>();
        for (String key : settings.keys()) {
            previous.put(key, settings.get(key, ""));
        }

        boolean hasPaper = !Files.notExists(paper);
        boolean hasRecent = !Files.notExists(recent);
        if (!hasPaper && !hasRecent) {
            settings.clear();
            settings.flush();
            return;
        }
        Path primary = hasPaper ? paper : recent;
        try (Connection connection = SqliteUtils.connect(primary)) {
            if (hasPaper && hasRecent) {
                SqliteUtils.update(connection, "ATTACH DATABASE ? AS homedb", recent.toString());
            }
            SqliteUtils.inTransaction(connection, () -> {
                if (hasPaper) {
                    clear(connection, "main", "imports", "paper", "notebook_paper");
                }
                if (hasRecent) {
                    clear(connection, hasPaper ? "homedb" : "main", "recent", "notebook_position");
                }
                try {
                    settings.clear();
                    settings.flush();
                } catch (BackingStoreException failure) {
                    throw new SQLException(failure);
                }
            });
        } catch (SQLException failure) {
            try {
                previous.forEach(settings::put);
                settings.flush();
            } catch (BackingStoreException restoreFailure) {
                failure.addSuppressed(restoreFailure);
            }
            throw new IOException(failure);
        }
    }

    private static void clear(Connection connection, String schema, String... tables) throws SQLException {
        for (String table : tables) {
            try (PreparedStatement query = SqliteUtils.prepare(connection,
                    "SELECT 1 FROM " + schema + ".sqlite_schema WHERE type='table' AND name=?", table);
                 ResultSet found = query.executeQuery()) {
                if (!found.next()) {
                    continue;
                }
            }
            try (Statement sql = connection.createStatement()) {
                sql.executeUpdate("DELETE FROM " + schema + "." + table);
            }
        }
    }
}
