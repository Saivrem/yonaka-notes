package org.dustyroom.notes.be.persistence;

import java.sql.ResultSet;
import java.sql.Statement;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.utils.SqliteUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class PaperStoreTest {
    @Test
    void migratesExistingOverridesAndCopiesNotebookDefaultsIndependently(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("v1.sqlite3");
        UUID original = UUID.randomUUID();
        UUID copy = UUID.randomUUID();
        try (Connection connection = SqliteUtils.connect(file)) {
            SqliteUtils.update(connection, """
                    CREATE TABLE paper (document TEXT, page INTEGER, preset TEXT, PRIMARY KEY(document,page))
                    """);
            SqliteUtils.update(connection, "INSERT INTO paper VALUES (?,0,'RULED')", original.toString());
            try (java.sql.Statement sql = connection.createStatement()) {
                sql.execute("PRAGMA user_version = 1");
            }
        }
        PaperStore store = new PaperStore(file);
        assertEquals(Paper.PLAIN, store.load(original).defaultPaper());
        assertEquals(Map.of(0, Paper.RULED), store.load(original).overrides());
        store.applyToNotebook(original, Paper.GRID);
        assertTrue(store.load(original).overrides().isEmpty());
        store.set(original, 1, Paper.PLAIN);
        store.copy(original, copy);
        store.applyToNotebook(original, Paper.DOTS);
        PaperStore reopened = new PaperStore(file);
        assertEquals(Paper.GRID, reopened.load(copy).defaultPaper());
        assertEquals(Map.of(1, Paper.PLAIN), reopened.load(copy).overrides());
        assertEquals(Paper.DOTS, reopened.load(original).defaultPaper());
        assertTrue(reopened.load(original).overrides().isEmpty());
    }

    @Test
    void rollbackLeavesSettingsAndConnectionUsable(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("settings.sqlite3");
        PaperStore store = new PaperStore(file);
        UUID id = UUID.randomUUID();
        store.set(id, 0, Paper.DOTS);
        try (Connection connection = SqliteUtils.connect(file)) {
            assertThrows(SQLException.class, () -> SqliteUtils.inTransaction(connection, () -> {
                SqliteUtils.update(connection, "DELETE FROM paper WHERE document=?", id.toString());
                SqliteUtils.inTransaction(connection, () -> fail("Nested transaction executed"));
            }));
            assertTrue(connection.getAutoCommit());
        }
        assertEquals(Map.of(0, Paper.DOTS), new PaperStore(file).load(id).overrides());
    }

    @Test
    void preservesNewerColumnsAndSchemaVersion(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("settings.sqlite3");
        PaperStore store = new PaperStore(file);
        UUID id = store.identify("source");
        store.applyToNotebook(id, Paper.RULED);
        store.set(id, 0, Paper.DOTS);
        try (Connection connection = SqliteUtils.connect(file);
             Statement sql = connection.createStatement()) {
            sql.execute("ALTER TABLE paper ADD COLUMN annotation TEXT DEFAULT ''");
            sql.execute("UPDATE paper SET annotation='future data'");
            sql.execute("PRAGMA user_version = 3");
        }
        store.set(id, 0, Paper.GRID);
        assertEquals(Paper.RULED, store.loadLegacy(id).defaultPaper());
        assertEquals(Map.of(0, Paper.GRID), store.load(id).overrides());
        try (Connection connection = SqliteUtils.connect(file);
             Statement sql = connection.createStatement();
             ResultSet row = sql.executeQuery("SELECT annotation, user_version FROM paper, pragma_user_version")) {
            assertTrue(row.next());
            assertEquals("future data", row.getString(1));
            assertEquals(3, row.getInt(2));
        }
    }
}
