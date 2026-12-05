package org.dustyroom.notes.be.persistence;

import java.util.List;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.support.persistence.PersistenceTestBase;
import org.dustyroom.notes.support.persistence.SettingsFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.*;

class LocalSettingsTest extends PersistenceTestBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/persistence/reset/partial/layouts.csv", numLinesToSkip = 1)
    void clearsOnlyTheExistingLegacyStores(String layout, boolean paperExists, boolean homeExists) throws Exception {
        SettingsFixture settings = settingsInPathWithPunctuation();
        settings.loadPartial(paperExists, homeExists);

        settings.reset();
        settings.assertPartialReset(paperExists, homeExists);
    }

    @Test
    void clearsSettingsAndHistoryAndPreservesUserFiles() throws Exception {
        SettingsFixture settings = getSettingsFixture();
        settings.loadWithSavedPage(4);
        settings.assertState("populated");

        settings.reset();
        settings.assertState("cleared");
    }

    @Test
    void failureClearingRecentRollsBackBothDatabasesAndPreservesPreferences() throws Exception {
        SettingsFixture settings = getSettingsFixture();
        settings.loadWithSavedPage(4);
        List<String> original = settings.readDatabaseRows();

        settings.assertResetRejectedByTrigger();
        assertEquals(original, settings.readDatabaseRows());
        settings.assertState("populated");
        settings.reset();
        settings.assertState("cleared");
    }

    @Test
    void failedCommitRestoresClearedPreferencesAndBothDatabasesBeforeRetry() throws Exception {
        SettingsFixture settings = getSettingsFixture();
        settings.loadWithSavedPage(4);
        List<String> original = settings.readDatabaseRows();

        settings.assertResetFailsAtCommit();
        assertEquals(original, settings.readDatabaseRows());
        settings.assertState("populated");
        settings.reset();
        settings.assertState("cleared");
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/persistence/home/legacy-layouts.csv", numLinesToSkip = 1)
    void oldClientsCanReplaceHistoryWithoutLosingSavedPage(String layout, boolean withPositionTable, int initialPage)
            throws Exception {
        SettingsFixture settings = getSettingsFixture();
        settings.loadLegacy(withPositionTable);
        assertEquals(initialPage, getProfile().recent().savedPage(DOCUMENT));

        getProfile().recent().savePage(DOCUMENT, 4);
        assertEquals(4, getProfile().recent().savedPage(DOCUMENT));
        settings.replaceLegacyEntry();
        settings.assertState("populated");
    }

    @Test
    void resettingOneProfilePreservesTheOtherWithTheSameDocument() throws Exception {
        SettingsFixture first = getSettingsFixture();
        first.loadWithSavedPage(4);

        NotebookProfile other = newProfile("second");
        SettingsFixture second = new SettingsFixture(other);
        second.loadWithSavedPage(2);
        other.papers().applyToNotebook(DOCUMENT, Paper.GRID);

        first.assertState("populated");
        first.reset();
        first.assertState("cleared");
        second.assertState("second");
    }
}
