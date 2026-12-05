package org.dustyroom.notes.support.persistence;

import com.google.gson.reflect.TypeToken;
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
import java.util.UUID;
import java.util.prefs.BackingStoreException;
import java.util.prefs.InvalidPreferencesFormatException;
import java.util.prefs.Preferences;
import org.dustyroom.notes.be.models.NotebookPaper;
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
        home = profile.directory().resolve("home.sqlite3");
    }

    public void load() throws Exception {
        profile.papers().load(DOCUMENT);
        seed(profile.database(), "reset/settings.sql");
        seed(home, "home/legacy.sql");
        importPreferences();
        for (Map.Entry<String, String> entry : userFiles().entrySet()) {
            Path file = profile.directory().resolve(entry.getKey());
            Files.createDirectories(file.getParent());
            try (InputStream input = PERSISTENCE.open(entry.getValue())) {
                Files.copy(input, file);
            }
        }
    }

    private void importPreferences() throws IOException, InvalidPreferencesFormatException, BackingStoreException {
        Preferences node = profile.preferences();
        try (InputStream input = PERSISTENCE.open("reset/preferences.xml")) {
            String template = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            String xml = template.formatted(node.parent().name(), node.name());
            Preferences.importPreferences(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        }
        node.flush();
    }

    public void rejectDeletes() throws Exception {
        seed(home, "home/reject-delete.sql");
    }

    public void replaceLegacyEntry() throws Exception {
        seed(home, "home/legacy-replace.sql");
    }

    public void reset() throws IOException, BackingStoreException {
        LocalSettings.reset(profile.database(), profile.preferences());
    }

    public void assertState(String name) throws Exception {
        PERSISTENCE.assertByExpected("reset/" + name + ".json", State.class, readState());
        for (Map.Entry<String, String> entry : userFiles().entrySet()) {
            try (InputStream original = PERSISTENCE.open(entry.getValue())) {
                assertArrayEquals(original.readAllBytes(), Files.readAllBytes(profile.directory().resolve(entry.getKey())),
                        entry.getKey());
            }
        }
    }

    private static Map<String, String> userFiles() throws IOException {
        return PERSISTENCE.json("reset/user-files.json", new TypeToken<Map<String, String>>() {});
    }

    private record State(NotebookPaper paper, UUID imported, Map<String, String> preferences, int page,
                         List<String> recent) {}

    private State readState() throws Exception {
        Preferences node = profile.preferences();
        node.sync();
        Map<String, String> preferences = new HashMap<>();
        for (String key : node.keys()) {
            preferences.put(key, node.get(key, null));
        }

        PaperStore papers = profile.papers();
        return new State(papers.load(DOCUMENT), papers.findImport("old-tiff"), preferences,
                profile.recent().savedPage(DOCUMENT), recentPaths());
    }

    private List<String> recentPaths() throws SQLException {
        try (Connection connection = SqliteUtils.connectReadOnly(home);
             Statement sql = connection.createStatement();
             ResultSet rows = sql.executeQuery("SELECT path FROM recent ORDER BY path")) {
            List<String> paths = new ArrayList<>();
            while (rows.next()) {
                paths.add(rows.getString(1));
            }
            return paths;
        }
    }
}
