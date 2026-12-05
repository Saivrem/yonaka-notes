package org.dustyroom.notes.support.persistence;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.be.utils.SqliteUtils;
import org.dustyroom.notes.support.ProfileTestBase;

import static org.dustyroom.notes.support.FixtureFiles.PERSISTENCE;

public abstract class PersistenceTestBase extends ProfileTestBase {
    protected static final UUID DOCUMENT = UUID.fromString("00000000-0000-0000-0000-000000000001");
    protected static final UUID COPY = UUID.fromString("00000000-0000-0000-0000-000000000002");

    protected final PaperFixture getPaperFixture() {
        return resource(PaperFixture.class, () -> new PaperFixture(getProfile()));
    }

    protected final DeleteFixture getDeleteFixture() {
        return resource(DeleteFixture.class, () -> new DeleteFixture(getProfile(), getSettingsFixture()));
    }

    protected final DeleteFixture newDeleteFixture(String name) throws IOException {
        NotebookProfile profile = newProfile(name);
        return new DeleteFixture(profile, new SettingsFixture(profile));
    }

    protected final RecentFixture getRecentFixture() {
        return resource(RecentFixture.class, () -> new RecentFixture(getProfile()));
    }

    protected final SettingsFixture getSettingsFixture() {
        return resource(SettingsFixture.class, () -> new SettingsFixture(getProfile()));
    }

    protected final SettingsFixture settingsInPathWithPunctuation() throws IOException {
        String name = "notes #50% '日本語'";
        try {
            return new SettingsFixture(newProfile(name + "?"));
        } catch (InvalidPathException unsupportedName) {
            return new SettingsFixture(newProfile(name));
        }
    }

    static String query(String name) throws IOException {
        return readSql("queries/" + name + ".sql");
    }

    private static String readSql(String name) throws IOException {
        try (InputStream input = PERSISTENCE.open(name)) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    protected static void seed(Path database, String name) throws IOException, SQLException {
        try (Connection connection = SqliteUtils.connect(database);
             Statement statement = connection.createStatement()) {
            // SQLite JDBC executes the whole script, including compound trigger bodies.
            statement.executeUpdate(readSql(name));
        }
    }
}
