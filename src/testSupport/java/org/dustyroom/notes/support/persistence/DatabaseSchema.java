package org.dustyroom.notes.support.persistence;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import lombok.Value;
import org.dustyroom.notes.be.utils.SqliteUtils;

import static org.dustyroom.notes.support.persistence.PersistenceTestBase.query;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Value
class DatabaseSchema {
    int version;
    Map<String, String> objects;

    static DatabaseSchema read(Path database) throws IOException, SQLException {
        Map<String, String> objects = new HashMap<>();
        try (Connection connection = SqliteUtils.connectReadOnly(database);
             Statement query = connection.createStatement()) {
            try (ResultSet rows = query.executeQuery(query("schema-objects"))) {
                while (rows.next()) {
                    objects.put(rows.getString("name"), rows.getString("type"));
                }
            }
            try (ResultSet version = query.executeQuery(query("schema-version"))) {
                assertTrue(version.next());
                return new DatabaseSchema(version.getInt(1), objects);
            }
        }
    }
}
