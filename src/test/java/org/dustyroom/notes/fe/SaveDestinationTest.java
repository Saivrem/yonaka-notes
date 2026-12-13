package org.dustyroom.notes.fe;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

class SaveDestinationTest extends FileWorkflowBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/files/reserved-draft.csv", numLinesToSkip = 1)
    void reservedDraftIsRejectedBeforeLeavingTheEditor(String label, String destination) throws Exception {
        HomePanelSteps home = home();
        home.launch();
        home.drawInNewNotebook();
        SaveSteps saves = saves();
        saves.chooseReservedDraft(destination);
        home.tryReturnHome();
        home.assertEditingUnsavedInk();
        saves.assertReservedNameRejected();
    }

    @Test
    void decliningReplacementOnSaveAsKeepsBothTheFileAndTheUnsavedInk() throws Exception {
        editor().launchWithInk();
        SaveSteps saves = saves();
        saves.declineReplacement("home/blue-ink.tif");
        saves.assertDeclinedReplacement("home/blue-ink.tif");
    }

    @Test
    void cancellingRecoveryOnHomeKeepsTheFailedSnapshotAvailable() throws Exception {
        HomePanelSteps home = home();
        home.returnHomeWithFailedFirstSave();
        SaveSteps saves = saves();
        saves.cancelRecovery();
        home.awaitPendingCardWithRetry();
        saves.recoverFromHome();
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/files/recovery-timing.csv", numLinesToSkip = 1)
    void recoveringAClosedNotebookPreservesSaveOrderAndTheActiveNotebook(String label, boolean duringDialog) throws Exception {
        editor().launchWithInk();
        SaveSteps saves = saves();
        saves.failTwoSavesAndSwitchNotebook();
        saves.rejectRecoveryOverActiveNotebook(duringDialog);
        saves.recoverBothVersions();
    }

    @Test
    void anotherNotebookCannotClaimThePendingFirstSave() throws Exception {
        editor().launchWithInk();
        SaveSteps saves = saves();
        saves.choosePendingNameInSecondNotebook();
        saves.assertOnlyFirstNotebookPublished();
    }

    @Test
    void retryKeepsAnUnrelatedNotebookAtTheOldPath() throws Exception {
        SaveSteps saves = saves();
        saves.failReplacementAfterMovingFolder("home/red-ink.tif");
        saves.retryAfterReplacement("home/blue-ink.tif");
        saves.retryAfterMovingConflictingFile("home/blue-ink.tif");
    }

    @Test
    void retryCanStillReplaceTheOriginalNotebook() throws Exception {
        SaveSteps saves = saves();
        saves.failReplacementAfterMovingFolder("home/red-ink.tif");
        saves.retryAfterRestoringOriginal();
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/files/failed-destinations.csv", numLinesToSkip = 1)
    void failuresForDistinctCaseVariantsHaveIndependentActions(String label, String first, String second) throws Exception {
        saves().failBothDestinations(first, second);
    }

    @Test
    void newSaveAndRetryKeepAFileCreatedAfterChoosingThePath() throws Exception {
        editor().launchWithInk();
        SaveSteps saves = saves();
        saves.occupyDestinationBeforePublication("home/blue-ink.tif");
        saves.retryOccupiedDestination();
        saves.assertOccupiedFileUnchanged("home/blue-ink.tif");
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/files/failed-destinations.csv", numLinesToSkip = 1)
    void discardingAFailedSaveResumesAnUnprovenAlias(String label, String first, String second) throws Exception {
        SaveSteps saves = saves();
        saves.queueTwoPossibleDestinations(first, second);
        saves.discardFirstDestination(first);
    }
}
