package org.dustyroom.notes.support.persistence;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.prefs.BackingStoreException;
import java.util.prefs.InvalidPreferencesFormatException;
import java.util.prefs.Preferences;
import org.dustyroom.notes.be.persistence.LocalSettings;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.be.utils.SqliteUtils;

import static org.dustyroom.notes.support.persistence.PersistenceTestBase.*;
import static org.dustyroom.notes.support.FixtureFiles.PERSISTENCE;
import static org.junit.jupiter.api.Assertions.*;

public final class SettingsFixture {
    private final NotebookProfile profile;
    private final Path home;

    public SettingsFixture(NotebookProfile profile) {
        this.profile = profile;
        home = profile.getDirectory().resolve("home.sqlite3");
    }

    public void loadWithSavedPage(int page) throws Exception {
        loadLegacy(false);
        profile.recent().savePage(DOCUMENT, page);
    }

    public void loadLegacy(boolean withPositionTable) throws Exception {
        profile.papers().load(DOCUMENT);
        seed(profile.getDatabase(), "reset/settings.sql");
        seed(home, "home/legacy.sql");
        if (withPositionTable) {
            seed(home, "home/legacy-position.sql");
        }
        installUserSettings();
    }

    public void loadPartial(boolean paperExists, boolean homeExists) throws Exception {
        if (paperExists) {
            seed(profile.getDatabase(), "paper/v1.sql");
        }
        if (homeExists) {
            seed(home, "home/legacy.sql");
        }
        installUserSettings();
        assertPartialDatabases(paperExists, homeExists, 1);
        assertEquals(PERSISTENCE.json("reset/populated.json", SettingsState.class).getPreferences(), readPreferences());
    }

    public void assertPartialReset(boolean paperExists, boolean homeExists) throws Exception {
        assertPartialDatabases(paperExists, homeExists, 0);
        assertEquals(Map.of(), readPreferences());
        assertUserFiles();
    }

    private void assertPartialDatabases(boolean paperExists, boolean homeExists, int rows) throws Exception {
        assertPartialDatabase(profile.getDatabase(), "paper", paperExists, rows);
        assertPartialDatabase(home, "home", homeExists, rows);
    }

    private static void assertPartialDatabase(Path path, String name, boolean exists, int expectedRows) throws Exception {
        if (!exists) {
            assertTrue(Files.notExists(path), path.toString());
            return;
        }
        PERSISTENCE.assertByExpected("reset/partial/" + name + "-schema.json", DatabaseSchema.class, DatabaseSchema.read(path));
        try (Connection connection = SqliteUtils.connectReadOnly(path);
             Statement sql = connection.createStatement();
             ResultSet row = sql.executeQuery(query("count-legacy-" + name))) {
            assertTrue(row.next());
            assertEquals(expectedRows, row.getInt(1), path.toString());
        }
    }

    private void installUserSettings() throws Exception {
        importPreferences();
        for (Map.Entry<String, String> entry : userFiles().entrySet()) {
            Path file = profile.getDirectory().resolve(entry.getKey());
            Files.createDirectories(file.getParent());
            try (InputStream input = PERSISTENCE.open(entry.getValue())) {
                Files.copy(input, file);
            }
        }
    }

    private void importPreferences() throws IOException, InvalidPreferencesFormatException, BackingStoreException {
        Preferences node = profile.getPreferences();
        try (InputStream input = PERSISTENCE.open("reset/preferences.xml")) {
            String template = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            String xml = template.formatted(node.parent().name(), node.name());
            Preferences.importPreferences(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        }
        node.flush();
    }

    public void assertResetRejectedByTrigger() throws Exception {
        seed(home, "home/reject-delete.sql");
        try {
            SqliteFailures.assertTriggerRejects(this::reset, "fixture rejected recent deletion");
        } finally {
            seed(home, "home/allow-delete.sql");
        }
    }

    public void assertResetFailsAtCommit() throws Exception {
        Preferences node = profile.getPreferences();
        assertNotNull(node.get("theme", null));
        SqliteFailures.assertBusyAtCommit(home, this::reset, () -> node.get("theme", null) == null);
    }

    public List<String> readDatabaseRows() throws SQLException, IOException {
        List<String> rows = new ArrayList<>();
        readRows(profile.getDatabase(), "all-paper", rows);
        readRows(home, "all-home", rows);
        return rows;
    }

    private static void readRows(Path file, String name, List<String> rows) throws SQLException, IOException {
        try (Connection connection = SqliteUtils.connectReadOnly(file);
             Statement sql = connection.createStatement();
             ResultSet result = sql.executeQuery(query(name))) {
            while (result.next()) {
                rows.add(result.getString(1));
            }
        }
    }

    public void replaceLegacyEntry() throws Exception {
        seed(home, "home/legacy-replace.sql");
    }

    public void reset() throws IOException, BackingStoreException {
        LocalSettings.reset(profile.getDatabase(), profile.getPreferences());
    }

    public void assertState(String name) throws Exception {
        PERSISTENCE.assertByExpected("reset/" + name + ".json", SettingsState.class, readState());
        assertUserFiles();
    }

    private void assertUserFiles() throws IOException {
        for (Map.Entry<String, String> entry : userFiles().entrySet()) {
            try (InputStream original = PERSISTENCE.open(entry.getValue())) {
                assertArrayEquals(original.readAllBytes(), Files.readAllBytes(profile.getDirectory().resolve(entry.getKey())),
                        entry.getKey());
            }
        }
    }

    private static Map<String, String> userFiles() throws IOException {
        return PERSISTENCE.jsonMap("reset/user-files.json", String.class);
    }

    private Map<String, String> readPreferences() throws BackingStoreException {
        Preferences node = profile.getPreferences();
        node.sync();
        Map<String, String> preferences = new HashMap<>();
        for (String key : node.keys()) {
            preferences.put(key, node.get(key, null));
        }

        return preferences;
    }

    private SettingsState readState() throws Exception {
        PaperStore papers = profile.papers();
        return new SettingsState(papers.load(DOCUMENT), papers.findImport("old-tiff"), readPreferences(),
                profile.recent().savedPage(DOCUMENT), recentPaths());
    }

    private List<String> recentPaths() throws SQLException, IOException {
        try (Connection connection = SqliteUtils.connectReadOnly(home);
             Statement sql = connection.createStatement();
             ResultSet rows = sql.executeQuery(query("recent-paths"))) {
            List<String> paths = new ArrayList<>();
            while (rows.next()) {
                Path path = Path.of(rows.getString(1));
                paths.add(path.isAbsolute() ? profile.getDirectory().relativize(path).toString() : path.toString());
            }
            return paths;
        }
    }
}
