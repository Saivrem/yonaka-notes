package org.dustyroom.notes.be.persistence;

import org.dustyroom.notes.be.models.NotebookPaper;
import org.dustyroom.notes.be.models.Paper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.dustyroom.notes.support.FixtureFiles.PERSISTENCE;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PaperStoreTest extends PersistenceTestBase {
    private PaperFixture paper;

    @BeforeEach
    void openPaperFixture() {
        paper = new PaperFixture(profile);
    }

    @Test
    void migratesExistingOverridesAndCopiesNotebookDefaultsIndependently() throws Exception {
        seed(profile.database(), "paper/v1.sql");
        PaperStore store = profile.papers();
        paper.assertPaper("migrated", DOCUMENT);

        store.applyToNotebook(DOCUMENT, Paper.GRID);
        paper.assertPaper("applied", DOCUMENT);
        store.set(DOCUMENT, 1, Paper.PLAIN);
        store.copy(DOCUMENT, COPY);
        store.applyToNotebook(DOCUMENT, Paper.DOTS);

        paper.assertPaper("copied", COPY);
        paper.assertPaper("original", DOCUMENT);
    }

    @Test
    void rollbackLeavesSettingsAndConnectionUsable() throws Exception {
        profile.papers().set(DOCUMENT, 0, Paper.DOTS);
        paper.rejectNestedTransaction();
        paper.assertPaper("rolled-back", DOCUMENT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"paper/v3", "paper/v4"})
    void preservesNewerColumnsAndSchemaVersion(String fixture) throws Exception {
        PaperStore store = profile.papers();
        store.applyToNotebook(DOCUMENT, Paper.RULED);
        store.set(DOCUMENT, 0, Paper.DOTS);
        seed(profile.database(), fixture + "/setup.sql");

        store.set(DOCUMENT, 0, Paper.GRID);
        paper.assertPaper("future", DOCUMENT);
        assertEquals(PERSISTENCE.json("paper/future.json", NotebookPaper.class), store.loadLegacy(DOCUMENT));
        paper.assertFutureSchema(fixture);
    }
}
