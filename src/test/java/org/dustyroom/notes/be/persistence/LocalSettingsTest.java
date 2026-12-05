package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.support.persistence.PersistenceTestBase;
import org.dustyroom.notes.support.persistence.SettingsFixture;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LocalSettingsTest extends PersistenceTestBase {
    @Test
    void clearsSettingsAndHistoryAndPreservesUserFiles() throws Exception {
        SettingsFixture settings = getSettingsFixture();
        settings.load();
        getProfile().recent().savePage(DOCUMENT, 4);
        settings.assertState("populated");

        settings.reset();
        settings.assertState("cleared");
    }

    @Test
    void failureClearingRecentRollsBackBothDatabasesAndPreservesPreferences() throws Exception {
        SettingsFixture settings = getSettingsFixture();
        settings.load();
        getProfile().recent().savePage(DOCUMENT, 4);
        settings.rejectDeletes();

        assertThrows(IOException.class, settings::reset);
        settings.assertState("populated");
    }

    @Test
    void oldClientsCanReplaceHistoryWithoutLosingSavedPage() throws Exception {
        SettingsFixture settings = getSettingsFixture();
        settings.load();
        assertEquals(0, getProfile().recent().savedPage(DOCUMENT));

        getProfile().recent().savePage(DOCUMENT, 4);
        assertEquals(4, getProfile().recent().savedPage(DOCUMENT));
        settings.replaceLegacyEntry();
        settings.assertState("populated");
    }

    @Test
    void resettingOneProfilePreservesTheOtherWithTheSameDocument() throws Exception {
        SettingsFixture first = getSettingsFixture();
        first.load();
        getProfile().recent().savePage(DOCUMENT, 4);

        NotebookProfile other = newProfile("second");
        SettingsFixture second = new SettingsFixture(other);
        second.load();
        other.papers().applyToNotebook(DOCUMENT, Paper.GRID);
        other.recent().savePage(DOCUMENT, 2);

        first.assertState("populated");
        first.reset();
        first.assertState("cleared");
        second.assertState("second");
    }
}
