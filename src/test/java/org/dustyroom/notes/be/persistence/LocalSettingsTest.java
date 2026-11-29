package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.utils.SqliteUtils;
import org.dustyroom.notes.support.MemoryPreferences;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class LocalSettingsTest {
    @Test
    void clearsSettingsAndHistoryAndPreservesUserFiles(@TempDir Path directory) throws Exception {
        Path database = directory.resolve("settings.sqlite3");
        PaperStore paper = new PaperStore(database);
        UUID id = paper.identify("old-tiff");
        paper.applyToNotebook(id, Paper.RULED);
        paper.set(id, 0, Paper.DOTS);
        Path home = directory.resolve("home.sqlite3");
        try (Connection connection = SqliteUtils.connect(home); Statement sql = connection.createStatement()) {
            sql.execute("""
                    CREATE TABLE recent (path TEXT PRIMARY KEY, uuid TEXT NOT NULL,
                                         cover BLOB NOT NULL, opened INTEGER NOT NULL)
                    """);
            sql.execute("INSERT INTO recent VALUES ('note.tif', 'old-id', x'00', 1)");
        }
        RecentNotebooks recent = new RecentNotebooks(home);
        assertEquals(0, recent.savedPage(id));
        recent.savePage(id, 4);
        assertEquals(4, new RecentNotebooks(home).savedPage(id));
        try (Connection connection = SqliteUtils.connect(home); Statement sql = connection.createStatement()) {
            sql.execute("INSERT OR REPLACE INTO recent VALUES ('note.tif', 'old-id', x'00', 2)");
        }
        assertEquals(4, recent.savedPage(id));
        List<String> files = List.of("note.tif", "draft.tif", "draft-source.tif",
                "backgrounds/guide.png", "translations/custom.json");
        for (String file : files) {
            Path path = directory.resolve(file);
            Files.createDirectories(path.getParent());
            Files.writeString(path, file);
        }
        MemoryPreferences prefs = new MemoryPreferences();
        prefs.put("theme", "Dark");
        prefs.put("language", "ja-JP");
        prefs.put("notebookFolder", "custom");
        LocalSettings.reset(database, prefs);
        assertEquals(0, recent.savedPage(id));
        assertEquals(0, prefs.keys().length);
        assertNull(paper.findImport("old-tiff"));
        assertEquals(Paper.PLAIN, paper.load(id).defaultPaper());
        assertTrue(paper.load(id).overrides().isEmpty());
        try (Connection connection = SqliteUtils.connect(home); Statement sql = connection.createStatement();
             ResultSet row = sql.executeQuery("SELECT COUNT(*) FROM recent")) {
            assertTrue(row.next());
            assertEquals(0, row.getInt(1));
        }
        for (String file : files) {
            assertEquals(file, Files.readString(directory.resolve(file)));
        }
    }

    @Test
    void failureClearingRecentRollsBackLegacyLinks(@TempDir Path directory) throws Exception {
        Path database = directory.resolve("settings.sqlite3");
        PaperStore paper = new PaperStore(database);
        UUID id = paper.identify("old-tiff");
        try (Connection connection = SqliteUtils.connect(directory.resolve("home.sqlite3"));
             Statement sql = connection.createStatement()) {
            sql.execute("CREATE TABLE recent (path TEXT)");
            sql.execute("INSERT INTO recent VALUES ('note.tif')");
            sql.execute("CREATE TRIGGER protect BEFORE DELETE ON recent BEGIN SELECT RAISE(ABORT, 'failure'); END");
        }
        MemoryPreferences prefs = new MemoryPreferences();
        prefs.put("language", "ja-JP");
        assertThrows(IOException.class, () -> LocalSettings.reset(database, prefs));
        assertEquals(id, paper.findImport("old-tiff"));
        assertEquals("ja-JP", prefs.get("language", ""));
    }
}
