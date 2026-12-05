package org.dustyroom.notes.support.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.be.utils.SqliteUtils;

import static org.dustyroom.notes.support.FixtureFiles.PERSISTENCE;
import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.dustyroom.notes.support.persistence.PersistenceTestBase.seed;
import static org.junit.jupiter.api.Assertions.*;

public final class RecentFixture {
    private final Path directory;
    private final Path database;

    RecentFixture(NotebookProfile profile) {
        directory = profile.getDirectory();
        database = directory.resolve("home.sqlite3");
    }

    public Path install(String filename) throws IOException {
        return ROOT.copy("home/" + filename, directory.resolve(filename));
    }

    public void assertDatabaseMissing() {
        assertTrue(Files.notExists(database), database.toString());
    }

    public void moveNewestOpenTimeIntoFuture() throws IOException, SQLException {
        seed(database, "home/future-open.sql");
    }

    public void assertOpenedSince(Path file, long earliest) throws SQLException {
        long latest = System.currentTimeMillis();
        Long opened = readOpenTimes().get(directory.relativize(file).toString());
        assertNotNull(opened, file.toString());
        assertTrue(earliest <= opened && opened <= latest,
                () -> "Expected %s to open between %d and %d, got %d".formatted(file, earliest, latest, opened));
    }

    public void assertOpenTimes(String state) throws IOException, SQLException {
        Map<String, Long> expected = PERSISTENCE.jsonMap("home/" + state + ".json", Long.class);
        assertEquals(expected, readOpenTimes(), state);
    }

    public void applyMigrationFixture(String name) throws IOException, SQLException {
        seed(database, "home/migration/" + name);
    }

    public void assertMigrationState(String state) throws IOException, SQLException {
        Map<String, String> objects = new HashMap<>();
        try (Connection connection = SqliteUtils.connectReadOnly(database);
             Statement query = connection.createStatement()) {
            try (ResultSet rows = query.executeQuery("SELECT name, type FROM sqlite_schema WHERE name NOT GLOB 'sqlite_*'")) {
                while (rows.next()) {
                    objects.put(rows.getString("name"), rows.getString("type"));
                }
            }
            try (ResultSet version = query.executeQuery("PRAGMA user_version")) {
                assertTrue(version.next());
                HomeSchema actual = new HomeSchema(version.getInt(1), objects);
                PERSISTENCE.assertByExpected("home/migration/" + state + ".json", HomeSchema.class, actual);
            }
        }
    }

    private Map<String, Long> readOpenTimes() throws SQLException {
        Map<String, Long> times = new HashMap<>();
        try (Connection connection = SqliteUtils.connectReadOnly(database);
             Statement query = connection.createStatement();
             ResultSet rows = query.executeQuery("SELECT path, opened FROM recent")) {
            while (rows.next()) {
                String relative = directory.relativize(Path.of(rows.getString("path"))).toString();
                times.put(relative, rows.getLong("opened"));
            }
        }
        return times;
    }
}
