package org.dustyroom.notes.support.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.dustyroom.notes.be.models.NotebookPaper;
import org.dustyroom.notes.be.models.Paper;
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

    public byte[] readDatabaseBytes() throws IOException {
        return Files.readAllBytes(profile.getDatabase());
    }

    public void assertFutureSchema(String fixture) throws SQLException, IOException {
        PERSISTENCE.assertByExpected(fixture + "/schema.json", PaperSchema.class, readSchema());
    }

    public void assertPaper(String state, UUID document) throws IOException {
        PERSISTENCE.assertByExpected("paper/" + state + ".json", NotebookPaper.class, profile.papers().load(document));
    }

    public void blockOverrideRemoval() throws IOException, SQLException {
        profile.papers().load(DOCUMENT);
        seed(profile.getDatabase(), "paper/apply/reject-removal.sql");
    }

    public void allowOverrideRemoval() throws IOException, SQLException {
        seed(profile.getDatabase(), "paper/apply/allow-removal.sql");
    }

    public void assertStoredRows(String state) throws IOException, SQLException {
        List<PaperRow> expected = PERSISTENCE.jsonList("paper/apply/" + state + ".json", PaperRow.class);
        List<PaperRow> actual = new ArrayList<>();
        try (Connection connection = SqliteUtils.connectReadOnly(profile.getDatabase());
             Statement sql = connection.createStatement();
             ResultSet rows = sql.executeQuery("""
                     SELECT document, NULL AS page, preset FROM notebook_paper
                     UNION ALL SELECT document, page, preset FROM paper
                     ORDER BY document, page
                     """)) {
            while (rows.next()) {
                actual.add(new PaperRow(UUID.fromString(rows.getString("document")),
                        (Integer) rows.getObject("page"), Paper.valueOf(rows.getString("preset"))));
            }
        }
        assertEquals(expected, actual, state);
    }

    public void rejectNestedTransaction() throws SQLException {
        try (Connection connection = SqliteUtils.connect(profile.getDatabase())) {
            assertThrows(SQLException.class, () -> SqliteUtils.inTransaction(connection, () -> {
                SqliteUtils.update(connection, "DELETE FROM paper WHERE document=?", DOCUMENT.toString());
                SqliteUtils.inTransaction(connection, () -> fail("Nested transaction executed"));
            }));
            assertTrue(connection.getAutoCommit());
        }
    }

    private PaperSchema readSchema() throws SQLException {
        try (Connection connection = SqliteUtils.connectReadOnly(profile.getDatabase());
             Statement sql = connection.createStatement();
             ResultSet row = sql.executeQuery("SELECT annotation, user_version FROM paper, pragma_user_version")) {
            assertTrue(row.next());
            return new PaperSchema(row.getString(1), row.getInt(2));
        }
    }
}
