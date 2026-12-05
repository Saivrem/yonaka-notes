package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import org.dustyroom.notes.be.models.NotebookPaper;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.support.persistence.PaperFixture;
import org.dustyroom.notes.support.persistence.PersistenceTestBase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.dustyroom.notes.support.FixtureFiles.PERSISTENCE;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PaperStoreTest extends PersistenceTestBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/persistence/paper/read-only.csv", numLinesToSkip = 1)
    void loadsLegacyOverridesWithoutChangingTheVersionOneDatabase(String data, String expected) throws Exception {
        seed(getProfile().getDatabase(), data);
        PaperFixture fixture = getPaperFixture();
        byte[] original = fixture.readDatabaseBytes();

        NotebookPaper paper = getProfile().papers().loadLegacy(DOCUMENT);

        PERSISTENCE.assertByExpected(expected, NotebookPaper.class, paper);
        assertArrayEquals(original, fixture.readDatabaseBytes(), "SQLite v1 after loadLegacy");
    }

    @Test
    void migratesExistingOverridesAndCopiesNotebookDefaultsIndependently() throws Exception {
        seed(getProfile().getDatabase(), "paper/v1.sql");
        PaperStore store = getProfile().papers();
        getPaperFixture().assertPaper("migrated", DOCUMENT);

        store.applyToNotebook(DOCUMENT, Paper.GRID);
        getPaperFixture().assertPaper("applied", DOCUMENT);
        store.set(DOCUMENT, 1, Paper.PLAIN);
        store.copy(DOCUMENT, COPY);
        store.applyToNotebook(DOCUMENT, Paper.DOTS);

        getPaperFixture().assertPaper("copied", COPY);
        getPaperFixture().assertPaper("original", DOCUMENT);
    }

    @Test
    void rollbackLeavesSettingsAndConnectionUsable() throws Exception {
        getProfile().papers().set(DOCUMENT, 0, Paper.DOTS);
        getPaperFixture().rejectNestedTransaction();
        getPaperFixture().assertPaper("rolled-back", DOCUMENT);
    }

    @Test
    void failedOverrideRemovalRollsBackTheDefaultAndAllowsRetry() throws Exception {
        PaperFixture fixture = getPaperFixture();
        PaperStore store = getProfile().papers();
        fixture.blockOverrideRemoval();
        fixture.assertStoredRows("before");

        assertThrows(IOException.class, () -> store.applyToNotebook(DOCUMENT, Paper.GRID));
        fixture.assertStoredRows("before");

        fixture.allowOverrideRemoval();
        store.applyToNotebook(DOCUMENT, Paper.GRID);
        fixture.assertStoredRows("after");
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/persistence/paper/future-schemas.csv", numLinesToSkip = 1)
    void preservesNewerColumnsAndSchemaVersion(String fixture) throws Exception {
        PaperStore store = getProfile().papers();
        store.applyToNotebook(DOCUMENT, Paper.RULED);
        store.set(DOCUMENT, 0, Paper.DOTS);
        seed(getProfile().getDatabase(), fixture + "/setup.sql");

        store.set(DOCUMENT, 0, Paper.GRID);
        getPaperFixture().assertPaper("future", DOCUMENT);
        PERSISTENCE.assertByExpected("paper/future.json", NotebookPaper.class, store.loadLegacy(DOCUMENT));
        getPaperFixture().assertFutureSchema(fixture);
    }
}
