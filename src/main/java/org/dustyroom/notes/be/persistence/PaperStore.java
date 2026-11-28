package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.utils.SqliteUtils;

public final class PaperStore {
    private final Path database;

    public PaperStore(Path database) {
        this.database = database.toAbsolutePath();
    }

    public static PaperStore local() {
        String override = System.getProperty("yonaka.notes.database");
        Path path = override == null ? Path.of(System.getProperty("user.home"), ".yonaka-notes", "settings.sqlite3")
                : Path.of(override);
        return new PaperStore(path);
    }

    private Connection connect() throws SQLException, IOException {
        Files.createDirectories(database.getParent());
        Connection connection = SqliteUtils.connect(database);
        try (Statement schema = connection.createStatement()) {
            int version;
            try (ResultSet row = schema.executeQuery("PRAGMA user_version")) {
                row.next();
                version = row.getInt(1);
            }
            if (version == 1) {
                return connection;
            }
            if (version != 0) {
                throw new SQLException("Unsupported paper database version " + version);
            }
            SqliteUtils.inTransaction(connection, () -> {
                SqliteUtils.update(connection, """
                        CREATE TABLE IF NOT EXISTS imports (
                            sha256 TEXT PRIMARY KEY, document TEXT NOT NULL)
                        """);
                SqliteUtils.update(connection, """
                        CREATE TABLE IF NOT EXISTS paper (
                            document TEXT NOT NULL, page INTEGER NOT NULL, preset TEXT NOT NULL,
                            PRIMARY KEY(document, page))
                        """);
                schema.execute("PRAGMA user_version = 1");
            });
            return connection;
        } catch (SQLException | RuntimeException failure) {
            connection.close();
            throw failure;
        }
    }

    public UUID identify(String hash) throws IOException {
        try (Connection connection = connect()) {
            SqliteUtils.update(connection, "INSERT INTO imports VALUES (?, ?) ON CONFLICT DO NOTHING",
                    hash, UUID.randomUUID().toString());
            try (PreparedStatement query = SqliteUtils.prepare(connection, "SELECT document FROM imports WHERE sha256=?", hash);
                 ResultSet row = query.executeQuery()) {
                if (!row.next()) {
                    throw new SQLException("Missing import identity");
                }
                return UUID.fromString(row.getString(1));
            }
        } catch (SQLException failure) {
            throw new IOException("Could not identify imported notebook", failure);
        }
    }

    public Map<Integer, Paper> load(UUID id) throws IOException {
        Map<Integer, Paper> pages = new HashMap<>();
        try (Connection connection = connect();
             PreparedStatement query = SqliteUtils.prepare(connection, "SELECT page, preset FROM paper WHERE document=?", id.toString());
             ResultSet rows = query.executeQuery()) {
            while (rows.next()) {
                pages.put(rows.getInt(1), Paper.valueOf(rows.getString(2)));
            }
            return pages;
        } catch (SQLException | IllegalArgumentException failure) {
            throw new IOException("Could not read notebook paper", failure);
        }
    }

    public void set(UUID id, int page, Paper preset) throws IOException {
        try (Connection connection = connect()) {
            if (preset == Paper.PLAIN) {
                SqliteUtils.update(connection, "DELETE FROM paper WHERE document=? AND page=?", id.toString(), page);
            } else {
                SqliteUtils.update(connection, "INSERT OR REPLACE INTO paper VALUES (?, ?, ?)", id.toString(), page, preset.name());
            }
        } catch (SQLException failure) {
            throw new IOException("Could not store notebook paper", failure);
        }
    }

    public void copy(UUID original, UUID copy) throws IOException {
        try (Connection connection = connect()) {
            SqliteUtils.update(connection, """
                    INSERT INTO paper (document, page, preset)
                    SELECT ?, page, preset FROM paper WHERE document=?
                    """, copy.toString(), original.toString());
        } catch (SQLException failure) {
            throw new IOException("Could not copy notebook paper", failure);
        }
    }

    public void forget(UUID id) throws IOException {
        try (Connection connection = connect()) {
            SqliteUtils.update(connection, "DELETE FROM paper WHERE document=?", id.toString());
        } catch (SQLException failure) {
            throw new IOException("Could not remove unused paper settings", failure);
        }
    }
}
