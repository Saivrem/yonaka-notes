package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.dustyroom.notes.be.utils.SqliteUtils;
import org.dustyroom.notes.support.ProfileTestBase;

import static org.dustyroom.notes.support.FixtureFiles.PERSISTENCE;

abstract class PersistenceTestBase extends ProfileTestBase {
    static final UUID DOCUMENT = UUID.fromString("00000000-0000-0000-0000-000000000001");
    static final UUID COPY = UUID.fromString("00000000-0000-0000-0000-000000000002");

    static void seed(Path database, String name) throws IOException, SQLException {
        try (InputStream input = PERSISTENCE.open(name);
             Connection connection = SqliteUtils.connect(database);
             Statement statement = connection.createStatement()) {
            // SQLite JDBC executes the whole script, including compound trigger bodies.
            statement.executeUpdate(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
    }
}
