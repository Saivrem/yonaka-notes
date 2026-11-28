package org.dustyroom.notes.be.persistence;

import java.io.IOException;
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
        assertEquals(Map.of(0, Paper.DOTS), new PaperStore(file).load(id));
    }

    @Test
    void newerSchemaIsLeftIntact(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("settings.sqlite3");
        try (Connection connection = SqliteUtils.connect(file);
             java.sql.Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA user_version = 2");
        }
        assertThrows(IOException.class, () -> new PaperStore(file).load(UUID.randomUUID()));
        try (Connection connection = SqliteUtils.connect(file);
             java.sql.Statement statement = connection.createStatement();
             java.sql.ResultSet row = statement.executeQuery("PRAGMA user_version")) {
            assertTrue(row.next());
            assertEquals(2, row.getInt(1));
        }
    }
}
