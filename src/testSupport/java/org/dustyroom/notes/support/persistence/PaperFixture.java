package org.dustyroom.notes.support.persistence;

import java.io.IOException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.dustyroom.notes.be.models.NotebookPaper;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.be.utils.SqliteUtils;

import static org.dustyroom.notes.support.persistence.PersistenceTestBase.*;
import static org.dustyroom.notes.support.FixtureFiles.PERSISTENCE;
import static org.junit.jupiter.api.Assertions.*;

public final class PaperFixture {
    private final NotebookProfile profile;

    public PaperFixture(NotebookProfile profile) {
        this.profile = profile;
    }

    public void assertFutureSchema(String fixture) throws SQLException, IOException {
        PERSISTENCE.assertByExpected(fixture + "/schema.json", Schema.class, readSchema());
    }

    public void assertPaper(String state, UUID document) throws IOException {
        PERSISTENCE.assertByExpected("paper/" + state + ".json", NotebookPaper.class, profile.papers().load(document));
    }

    public void rejectNestedTransaction() throws SQLException {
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
