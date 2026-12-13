package org.dustyroom.notes.fe;

import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

class NotebookStartupTest extends FileWorkflowBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/startup/parent-paths.csv", numLinesToSkip = 1)
    void saveAndHomeUseTheOpenedDirectoryEntry(String label, String layout, String target, String alias) throws Exception {
        startup().openThroughDirectoryAlias(layout, target, alias);
        Edt.run(editor().page::clearInk);
        editor().save();
        startup().assertOnlyOpenedFileChanged();
    }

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
