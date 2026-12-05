package org.dustyroom.notes.fe;

import org.junit.jupiter.api.Test;

class NotebookStartupTest extends FileWorkflowBase {
    @Test
    void startsInTheLibraryWithoutBuildingTheEditor() throws Exception {
        startup().launch("library");
        startup().assertLibraryWithoutEditor();
    }

    @Test
    void preparesTheLibraryCardsBeforeCreatingTheWindow() throws Exception {
        startup().assertLibraryLoadsBeforeWindowCreation();
    }

    @Test
    void homeShowsTheHistoryFailureIfADirectlyOpenedFileDisappears() throws Exception {
        StartupSteps startup = startup();
        startup.launchAfterDisconnectingTheSource();
        startup.returnAfterHistoryUpdate();
        startup.assertMissingSourceNotice();
    }

    @Test
    void opensTheRequestedFileWithoutBuildingOrIndexingTheLibrary() throws Exception {
        startup().launch("direct");
        startup().assertDirectOpen();
        startup().quitAndCheckIndex();
    }

    @Test
    void returningHomeFromADirectlyOpenedFileLoadsTheLibrary() throws Exception {
        startup().launch("direct");
        startup().returnFromRequestedNotebook();
        startup().assertLibraryCard();
    }

    @Test
    void failedDirectOpenLeavesTheLibraryUsable() throws Exception {
        startup().launch("missing");
        startup().assertOpenError();
        startup().assertLibraryCard();
    }

    @Test
    void rejectsAReservedStartupPathAndOpensTheNextFile() throws Exception {
        startup().launchWithReservedFileFirst();
        startup().assertReservedPathRejectedAndNextFileOpened();
    }

    @Test
    void directOpenShowsTheSavedNotebookPage() throws Exception {
        startup().launchAtSavedPage();
        startup().assertSavedPageDisplayed();
    }

    @Test
    void opensStartupFilesInTheirRequestedOrder() throws Exception {
        startup().launch("queue");
        startup().assertAllRequestsOpened();
    }

    @Test
    void opensFinderFilesReceivedBeforeAndAfterTheWindowIsReady() throws Exception {
        startup().launchWithFinderRequests();
        startup().assertDirectOpen();
    }

    @Test
    void cancellingAnExternalOpenKeepsTheRecoveredDraft() throws Exception {
        drafts().prepareDraft("home/red-ink.tif");
        startup().launch("direct");
        startup().assertRecoveredDraftAfterCancel();
        drafts().assertDraft(true);
    }
}
