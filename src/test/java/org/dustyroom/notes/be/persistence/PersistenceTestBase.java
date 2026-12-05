package org.dustyroom.notes.be.persistence;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.dustyroom.notes.be.utils.SqliteUtils;
import org.dustyroom.notes.support.ProfileTestBase;

abstract class PersistenceTestBase extends ProfileTestBase {
    static final UUID DOCUMENT = UUID.fromString("00000000-0000-0000-0000-000000000001");
    static final UUID COPY = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final Gson JSON = new Gson();

    static InputStream resource(String name) throws IOException {
        InputStream input = PersistenceTestBase.class.getResourceAsStream("/persistence/" + name);
        if (input == null) {
            throw new IOException("Missing persistence fixture " + name);
        }
        return input;
    }

    static <T> T expected(String name, Class<T> type) throws IOException {
        return expected(name, TypeToken.get(type));
    }

    static <T> T expected(String name, TypeToken<T> type) throws IOException {
        try (Reader reader = new InputStreamReader(resource(name), StandardCharsets.UTF_8)) {
            return JSON.fromJson(reader, type);
        }
    }

    static void seed(Path database, String name) throws IOException, SQLException {
        try (InputStream input = resource(name);
             Connection connection = SqliteUtils.connect(database);
             Statement statement = connection.createStatement()) {
            // SQLite JDBC executes the whole script, including compound trigger bodies.
            statement.executeUpdate(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
    }
}
