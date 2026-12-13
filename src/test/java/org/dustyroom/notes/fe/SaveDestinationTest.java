package org.dustyroom.notes.fe;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

class SaveDestinationTest extends FileWorkflowBase {
    @Test
    void reservedDraftNameIsRejectedBeforeLeavingTheEditor() throws Exception {
        HomePanelSteps home = home();
        home.launch();
        home.drawInNewNotebook();
        saves().chooseReservedDraft();
        home.tryReturnHome();
        home.assertEditingUnsavedInk();
        saves().assertReservedNameRejected();
    }

    @Test
    void cancellingRecoveryOnHomeKeepsTheFailedSnapshotAvailable() throws Exception {
        HomePanelSteps home = home();
        home.launchWithNotebook();
        home.drawInNewNotebook();
        home.saveToUnavailableFolderAndReturn();
        home.awaitPendingCardWithRetry();
        saves().cancelRecovery();
        home.awaitPendingCardWithRetry();
        saves().recoverFromHome();
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/files/recovery-timing.csv", numLinesToSkip = 1)
    void recoveringAClosedNotebookPreservesSaveOrderAndTheActiveNotebook(String label, boolean duringDialog) throws Exception {
        editor().launchWithInk();
        saves().failTwoSavesAndSwitchNotebook();
        saves().rejectRecoveryOverActiveNotebook(duringDialog);
        saves().recoverBothVersions();
    }

    @Test
    void anotherNotebookCannotClaimThePendingFirstSave() throws Exception {
        editor().launchWithInk();
        saves().choosePendingNameInSecondNotebook();
        saves().assertOnlyFirstNotebookPublished();
    }

    @Test
    void retryKeepsAnUnrelatedNotebookAtTheOldPath() throws Exception {
        saves().failReplacementAfterMovingFolder("home/red-ink.tif");
        saves().retryAfterReplacement("home/blue-ink.tif");
        saves().retryAfterMovingConflictingFile("home/blue-ink.tif");
    }

    @Test
    void retryCanStillReplaceTheOriginalNotebook() throws Exception {
        saves().failReplacementAfterMovingFolder("home/red-ink.tif");
        saves().retryAfterRestoringOriginal();
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/files/failed-destinations.csv", numLinesToSkip = 1)
    void failuresForDistinctCaseVariantsHaveIndependentActions(String label, String first, String second) throws Exception {
        saves().failBothDestinations(first, second);
    }

    @Test
    void newSaveAndRetryKeepAFileCreatedAfterChoosingThePath() throws Exception {
        editor().launchWithInk();
        saves().occupyDestinationBeforePublication("home/blue-ink.tif");
        saves().retryOccupiedDestination();
        saves().assertOccupiedFileUnchanged("home/blue-ink.tif");
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/files/failed-destinations.csv", numLinesToSkip = 1)
    void discardingAFailedSaveResumesAnUnprovenAlias(String label, String first, String second) throws Exception {
        saves().queueTwoPossibleDestinations(first, second);
        saves().discardFirstDestination(first);
    }
}
