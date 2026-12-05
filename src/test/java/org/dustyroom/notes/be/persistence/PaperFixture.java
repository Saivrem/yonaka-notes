package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.dustyroom.notes.be.models.NotebookPaper;
import org.dustyroom.notes.be.utils.SqliteUtils;

import static org.dustyroom.notes.be.persistence.PersistenceTestBase.*;
import static org.dustyroom.notes.support.FixtureFiles.PERSISTENCE;
import static org.junit.jupiter.api.Assertions.*;

final class PaperFixture {
    private final NotebookProfile profile;

    PaperFixture(NotebookProfile profile) {
        this.profile = profile;
    }

    void assertFutureSchema(String fixture) throws SQLException, IOException {
        assertEquals(PERSISTENCE.json(fixture + "/schema.json", Schema.class), readSchema(), fixture);
    }

    void assertPaper(String state, UUID document) throws IOException {
        assertEquals(PERSISTENCE.json("paper/" + state + ".json", NotebookPaper.class), profile.papers().load(document), state);
    }

    void rejectNestedTransaction() throws SQLException {
        try (Connection connection = SqliteUtils.connect(profile.database())) {
            assertThrows(SQLException.class, () -> SqliteUtils.inTransaction(connection, () -> {
                SqliteUtils.update(connection, "DELETE FROM paper WHERE document=?", DOCUMENT.toString());
                SqliteUtils.inTransaction(connection, () -> fail("Nested transaction executed"));
            }));
            assertTrue(connection.getAutoCommit());
        }
    }

    private record Schema(String annotation, int version) {}

    private Schema readSchema() throws SQLException {
        try (Connection connection = SqliteUtils.connectReadOnly(profile.database());
             Statement sql = connection.createStatement();
             ResultSet row = sql.executeQuery("SELECT annotation, user_version FROM paper, pragma_user_version")) {
            assertTrue(row.next());
            return new Schema(row.getString(1), row.getInt(2));
        }
    }
}
