package org.dustyroom.notes.support.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.be.persistence.RecentNotebook;
import org.dustyroom.notes.be.utils.SqliteUtils;

import static org.dustyroom.notes.support.FixtureFiles.PERSISTENCE;
import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.dustyroom.notes.support.persistence.PersistenceTestBase.query;
import static org.dustyroom.notes.support.persistence.PersistenceTestBase.seed;
import static org.junit.jupiter.api.Assertions.*;

public final class RecentFixture {
    private final Path directory;
    private final Path database;
    private List<String> caseVariants;

    RecentFixture(NotebookProfile profile) {
        directory = profile.getDirectory();
        database = directory.resolve("home.sqlite3");
    }

    public Path install(String filename) throws IOException {
        return ROOT.copy("home/" + filename, directory.resolve(filename));
    }

    public Path installCaseVariants() throws IOException {
        ROOT.copy("home/red-ink.tif", directory.resolve("Book.tif"));
        Path opened = directory.resolve("book.tif");
        boolean sensitive = Files.notExists(opened);
        if (sensitive) {
            ROOT.copy("home/blue-ink.tif", opened);
        }
        caseVariants = PERSISTENCE.jsonListMap("home/case-paths.json", String.class)
                                  .get(sensitive ? "sensitive" : "insensitive");
        return opened;
    }

    public void assertCaseVariants(List<RecentNotebook> entries) {
        List<String> names = entries.stream()
                                    .map(RecentNotebook::getPath)
                                    .map(Path::getFileName)
                                    .map(Path::toString)
                                    .toList();
        assertEquals(caseVariants, names);
    }

    public void assertDatabaseMissing() {
        assertTrue(Files.notExists(database), database.toString());
    }

    public void moveNewestOpenTimeIntoFuture() throws IOException, SQLException {
        seed(database, "home/future-open.sql");
    }

    public void assertOpenedSince(Path file, long earliest) throws SQLException, IOException {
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
        PERSISTENCE.assertByExpected("home/migration/" + state + ".json", DatabaseSchema.class, DatabaseSchema.read(database));
    }

    private Map<String, Long> readOpenTimes() throws SQLException, IOException {
        Map<String, Long> times = new HashMap<>();
        try (Connection connection = SqliteUtils.connectReadOnly(database);
             Statement query = connection.createStatement();
             ResultSet rows = query.executeQuery(query("open-times"))) {
            while (rows.next()) {
                String relative = directory.relativize(Path.of(rows.getString("path"))).toString();
                times.put(relative, rows.getLong("opened"));
            }
        }
        return times;
    }
}
