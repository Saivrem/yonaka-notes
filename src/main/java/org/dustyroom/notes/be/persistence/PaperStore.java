package org.dustyroom.notes.be.persistence;

import org.dustyroom.notes.be.i18n.I18n;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.NotebookPaper;
import org.dustyroom.notes.be.utils.SqliteUtils;

public final class PaperStore {
    private final SqliteDatabase database;
    private final PaperRepository repository;

    public PaperStore(Path database) {
        this.database = new SqliteDatabase(database, SqliteSchema.PAPER);
        repository = new PaperRepository(this.database);
    }

    public static PaperStore local() {
        return new PaperStore(localDatabase());
    }

    public static Path localDatabase() {
        String override = System.getProperty("yonaka.notes.database");
        return override == null ? Path.of(System.getProperty("user.home"), ".yonaka-notes", "settings.sqlite3")
                : Path.of(override).toAbsolutePath();
    }

    void attach(Connection home) throws SQLException, IOException {
        try (Connection initialized = database.open()) {
            SqliteUtils.update(home, "ATTACH DATABASE ? AS settings", database.getPath().toString());
        }
    }

    void forgetAttached(Connection home, String id) throws SQLException {
        SqliteUtils.update(home, "DELETE FROM settings.imports WHERE document=?", id);
        SqliteUtils.update(home, "DELETE FROM settings.paper WHERE document=?", id);
        SqliteUtils.update(home, "DELETE FROM settings.notebook_paper WHERE document=?", id);
    }

    public boolean exists() {
        return Files.isRegularFile(database.getPath());
    }

    public UUID findImport(String hash) throws IOException {
        try (Connection connection = database.openReadOnly();
             PreparedStatement query = SqliteUtils.prepare(connection, "SELECT document FROM imports WHERE sha256=?", hash);
             ResultSet row = query.executeQuery()) {
            return row.next() ? UUID.fromString(row.getString(1)) : null;
        } catch (SQLException failure) {
            throw new IOException(I18n.text("error.legacyId"), failure);
        }
    }

    public UUID identify(String hash) throws IOException {
        try (Connection connection = database.open()) {
            SqliteUtils.update(connection, "INSERT INTO imports (sha256, document) VALUES (?, ?) ON CONFLICT DO NOTHING",
                    hash, UUID.randomUUID().toString());
            try (PreparedStatement query = SqliteUtils.prepare(connection, "SELECT document FROM imports WHERE sha256=?", hash);
                 ResultSet row = query.executeQuery()) {
                if (!row.next()) {
                    throw new SQLException("Missing import identity");
                }
                return UUID.fromString(row.getString(1));
            }
        } catch (SQLException failure) {
            throw new IOException(I18n.text("error.identify"), failure);
        }
    }

    public NotebookPaper load(UUID id) throws IOException {
        try (Connection connection = database.open()) {
            return readPaper(connection, id, true);
        } catch (SQLException | IllegalArgumentException failure) {
            throw new IOException(I18n.text("error.loadPaper"), failure);
        }
    }

    public NotebookPaper loadLegacy(UUID id) throws IOException {
        try (Connection connection = database.openReadOnly()) {
            return readPaper(connection, id, SqliteSchema.userVersion(connection) >= 2);
        } catch (SQLException | IllegalArgumentException failure) {
            throw new IOException(I18n.text("error.legacyPaper"), failure);
        }
    }

    private static NotebookPaper readPaper(Connection connection, UUID id, boolean hasDefault) throws SQLException {
        Paper defaultPaper = Paper.PLAIN;
        if (hasDefault) {
            try (PreparedStatement query = SqliteUtils.prepare(connection,
                    "SELECT preset FROM notebook_paper WHERE document=?", id.toString());
                 ResultSet row = query.executeQuery()) {
                if (row.next()) {
                    defaultPaper = Paper.valueOf(row.getString(1));
                }
            }
        }
        Map<Integer, Paper> pages = new HashMap<>();
        try (PreparedStatement query = SqliteUtils.prepare(connection,
                "SELECT page, preset FROM paper WHERE document=?", id.toString());
             ResultSet rows = query.executeQuery()) {
            while (rows.next()) {
                pages.put(rows.getInt(1), Paper.valueOf(rows.getString(2)));
            }
        }
        return new NotebookPaper(defaultPaper, pages);
    }

    public void set(UUID id, int page, Paper preset) throws IOException {
        try (Connection connection = database.open()) {
            SqliteUtils.update(connection, """
                    INSERT INTO paper (document, page, preset) VALUES (?, ?, ?)
                    ON CONFLICT(document, page) DO UPDATE SET preset=excluded.preset
                    """, id.toString(), page, preset.name());
        } catch (SQLException failure) {
            throw new IOException(I18n.text("error.savePaper"), failure);
        }
    }

    public void applyToNotebook(UUID id, Paper preset) throws IOException {
        try {
            repository.applyToNotebook(id, preset);
        } catch (SQLException failure) {
            throw new IOException(I18n.text("error.applyPaper"), failure);
        }
    }

    public void copy(UUID original, UUID copy) throws IOException {
        try (Connection connection = database.open()) {
            SqliteUtils.inTransaction(connection, () -> {
                SqliteUtils.update(connection, """
                        INSERT INTO notebook_paper (document, preset)
                        SELECT ?, preset FROM notebook_paper WHERE document=?
                        """, copy.toString(), original.toString());
                SqliteUtils.update(connection, """
                        INSERT INTO paper (document, page, preset)
                        SELECT ?, page, preset FROM paper WHERE document=?
                        """, copy.toString(), original.toString());
            });
        } catch (SQLException failure) {
            throw new IOException(I18n.text("error.copyPaper"), failure);
        }
    }

    public void forget(UUID id) throws IOException {
        try (Connection connection = database.open()) {
            SqliteUtils.inTransaction(connection, () -> {
                SqliteUtils.update(connection, "DELETE FROM paper WHERE document=?", id.toString());
                SqliteUtils.update(connection, "DELETE FROM notebook_paper WHERE document=?", id.toString());
            });
        } catch (SQLException failure) {
            throw new IOException(I18n.text("error.removePaper"), failure);
        }
    }
}
