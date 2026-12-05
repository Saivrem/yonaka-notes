package org.dustyroom.notes.be.persistence;

import org.dustyroom.notes.be.models.NotebookPaper;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.support.persistence.PersistenceTestBase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.dustyroom.notes.support.FixtureFiles.PERSISTENCE;

class PaperStoreTest extends PersistenceTestBase {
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

    @ParameterizedTest
    @ValueSource(strings = {"paper/v3", "paper/v4"})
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
