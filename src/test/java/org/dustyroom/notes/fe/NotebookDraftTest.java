package org.dustyroom.notes.fe;

import java.awt.Color;
import java.nio.file.Path;
import java.util.UUID;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.*;

class NotebookDraftTest extends FileWorkflowBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/drafts/history.csv", numLinesToSkip = 1)
    void returningToPendingSaveRetiresIntermediateCheckpointOnQuit(String scenario, boolean redo) throws Exception {
        DraftSteps drafts = drafts();
        drafts.launch();
        drafts.quitAfterReturningToPendingSave(redo);
        StartupSteps startup = startup();
        startup.launch("library");
        startup.assertLibraryWithoutEditor();
    }

    @Test
    void retryingTheFirstSaveRetiresRecoveryWrittenDuringFailedQuit() throws Exception {
        DraftSteps drafts = drafts();
        drafts.launch();
        saves().failFirstSave();
        drafts.quitWithFailedSave();
        window().retrySaveOnQuit();
        editor().assertSavedInk();
        drafts.assertDraft(false);
    }

    @Test
    void reopeningAfterRetryFreesTheDraftForTheNextNotebook() throws Exception {
        DraftSteps drafts = drafts();
        drafts.launch();
        saves().openForSaving("home/red-ink.tif");
        drafts.checkpointWhileReopenWaitsForRetry("home/blue-ink.tif");
        drafts.retryAndVerifyReopenedInk();
        drafts.startNextNotebook();
        drafts.checkpointInk();
    }

    @Test
    void firstPublicationKeepsUndoCheckpointWhenANewerRevisionIsQueued() throws Exception {
        DraftSteps drafts = drafts();
        drafts.launch();
        drafts.checkpointUndoDuringTwoSaves();
        drafts.assertDraftMatchesEditor();
    }

    @Test
    void leavingWithAPendingSaveKeepsRecoveryUntilRetrySucceeds() throws Exception {
        DraftSteps drafts = drafts();
        drafts.launch();
        drafts.leaveBeforeSaveFails();
        drafts.assertDraft(true);
        drafts.retryPreviousNotebookSave();
        editor().assertSavedInk();
        drafts.assertDraft(false);
    }

    @Test
    void discardingDuringDraftRetryFreesRecoveryForTheNewNotebook() throws Exception {
        DraftSteps drafts = drafts();
        drafts.launch();
        drafts.failFinalDraft();
        drafts.discardWhileRetryingDraft();
        drafts.checkpointInk();
    }

    @Test
    void retryingAnEarlierSaveCannotCloseTheEditorWhenTheNewDraftFails() throws Exception {
        DraftSteps drafts = drafts();
        drafts.launch();
        drafts.retryPreviousSaveDuringFinalDraft();
        drafts.retryFinalDraft();
    }

    @Test
    void pendingDiscardCannotCloseTheRestoredEditorAfterAnotherStroke() throws Exception {
        DraftSteps drafts = drafts();
        drafts.launch();
        editor().save();
        drafts.retrySaveAsDuringDiscard();
        drafts.saveAndVerifyLatestInk();
    }

    @Test
    void savingTheFailedDraftAsATiffRetiresItsRetryAction() throws Exception {
        DraftSteps drafts = drafts();
        drafts.launch();
        drafts.failFinalDraft();
        drafts.saveInsteadOfRetryingDraft();
        editor().assertSavedInk();
        drafts.assertDraft(false);
    }

    @Test
    void earlierRetryCannotFinishQuitWhenItsReplacementFails() throws Exception {
        DraftSteps drafts = drafts();
        drafts.launch();
        drafts.failFinalDraft();
        drafts.quitDuringRetryWithBlockedDraft();
        drafts.retryFinalDraft();
    }

    @Test
    void checkpointKeepsInkRestoredByUndoBeforePublication() throws Exception {
        drafts().launch();
        SaveSteps saves = saves();
        saves.openForSaving("home/red-ink.tif");
        saves.checkpointWhileClearIsPending();
    }

    @Test
    void quittingImmediatelyAfterDiscardingAFailedFirstSavePreservesRecoveryInk() throws Exception {
        DraftSteps drafts = drafts();
        drafts.launch();
        saves().failFirstSave();
        drafts.assertDraft(false);
        drafts.discardFailedSaveAndQuitImmediately();
        drafts.launch();
        editor().assertInk(Color.BLACK.getRGB(), false);
    }

    @Test
    void retryWaitsForAddedPageAndDoesNotResumeTheOldQuit() throws Exception {
        DraftSteps drafts = drafts();
        drafts.launch();
        drafts.failFinalDraft();
        drafts.retryWhileAppendingPage();
    }

    @Test
    void failedFinalDraftCanBeRetriedBeforeExit() throws Exception {
        DraftSteps drafts = drafts();
        drafts.launch();
        drafts.failFinalDraft();
        drafts.retryFinalDraft();
    }

    @Test
    void checkpointQuitRestoreAndDiscardThroughEditor() throws Exception {
        FileSession editor = editor();
        DraftSteps drafts = drafts();
        drafts.launch();
        drafts.assertDraft(false);
        drafts.checkpointInk();
        Edt.run(editor.files::requestQuit);
        editor.awaitQuit();
        assertEquals(0, editor.prompts);

        drafts.launch();
        editor.assertInk(Color.BLACK.getRGB(), false);
        drafts.cancelHome();
        drafts.assertDraft(true);
        editor.decision = SaveDecision.DISCARD;
        editor.chooseSource("missing.tif");
        editor.open();
        assertNotNull(editor.error);
        drafts.assertDraft(true);
        drafts.discardAtHome();
        drafts.assertDraft(false);
        assertEquals(3, editor.prompts);
    }

    @Test
    void restoredPagesSurviveNewCheckpointsAndFirstSave() throws Exception {
        DraftSteps drafts = drafts();
        drafts.prepareTwoPages();
        UUID original = drafts.restoreAndCheckpoint();
        drafts.launch();
        FileSession editor = editor();
        editor.save();
        assertNull(editor.error);
        drafts.assertDraft(false);
        drafts.assertSavedCheckpoint(original);
    }

    @Test
    void navigationInRestoredNotebookLeavesDraftUntouched() throws Exception {
        DraftSteps drafts = drafts();
        drafts.prepareTwoPages();
        drafts.launch();
        drafts.navigateWithoutCheckpoint();
    }

    @Test
    void movingAPageWithoutWritingUpdatesTheRecoveryOrder() throws Exception {
        DraftSteps drafts = drafts();
        drafts.launch();
        saves().openForSaving("pages/multipage/source.tif");
        drafts.checkpointLastPageMovedToFront();
        drafts.assertRecoveryOrder("reordered");
    }

    @Test
    void lateSaveCompletionKeepsNextNotebookRecoveryWithSameId() throws Exception {
        DraftSteps drafts = drafts();
        drafts.prepareDraft("home/red-ink.tif");
        drafts.replaceDraftAfterFirstSave("home/blue-ink.tif");
        drafts.assertRecoveryInk("home/blue-ink.tif");
    }

    @Test
    void occupiedRecoverySlotSurvivesAnotherNotebooksCheckpoint() throws Exception {
        DraftSteps drafts = drafts();
        drafts.prepareDraft("home/red-ink.tif");
        drafts.attemptCheckpointWhileFirstOwnsDraft("home/blue-ink.tif");
        drafts.assertRecoveryInk("home/red-ink.tif");
    }

    @Test
    void newestWaitingCheckpointRunsAfterInterveningWriterCommands() throws Exception {
        DraftSteps drafts = drafts();
        drafts.queueCheckpointsAcrossDocumentSwitch("home/red-ink.tif", "home/blue-ink.tif");
        drafts.assertRecoveryInk("home/blue-ink.tif");
    }

    @Test
    void retryOfEarlierSaveKeepsTheSameNotebooksNewerCheckpoint() throws Exception {
        DraftSteps drafts = drafts();
        drafts.prepareDraft("home/red-ink.tif");
        drafts.retrySaveAfterPaperCheckpoint(Paper.GRID);
        drafts.assertRecoveryPaper(Paper.GRID);
    }

    @Test
    void writingInAnotherNotebookCancelsAWaitingReopen() throws Exception {
        DraftSteps drafts = drafts();
        drafts.requestFirstNotebookWhileEditingSecond();
        drafts.writeInSecondNotebookBeforeFirstPublication();
        drafts.assertSecondNotebookStillAcceptsInput();
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/drafts/pending-open.csv", numLinesToSkip = 1)
    void acceptingANewDestinationCancelsReopenBeforeDiscardingTheDraft(String scenario, boolean goHome) throws Exception {
        DraftSteps drafts = drafts();
        drafts.leaveWhileReopenWaitsForSave(home(), goHome);
        drafts.assertNewInkRestoredAfterQuit();
    }

    @Test
    void cancellingNewKeepsTheWaitingReopen() throws Exception {
        drafts().cancelNewWhileReopenWaitsForSave();
    }

    @ParameterizedTest(name = "{0} through {1}")
    @CsvFileSource(resources = "/editor/drafts/reserved.csv", numLinesToSkip = 1)
    void rejectsUnpublishedRecoveryPathThroughDirectoryAlias(String filename, String layout, String alias) throws Exception {
        drafts().rejectUnpublishedReservedPath(filename, layout, alias);
    }

    @Test
    void successfulSaveKeepsDestinationWhenDraftCleanupFails() throws Exception {
        DraftSteps drafts = drafts();
        drafts.prepareDraft("home/red-ink.tif");
        drafts.launch();
        drafts.blockCleanup();
        drafts.saveAndCheckOpenedDestination();
        FileSession editor = editor();
        assertNotNull(editor.error);

        drafts.allowCleanup();
        editor.save();
        assertNull(editor.error);
        assertEquals(1, editor.saveDialogs);
        drafts.assertDraft(false);
    }

    @Test
    void scansOnlyTopLevelReadableTiffsAndKeepsOpenedPaths() throws Exception {
        DraftSteps drafts = drafts();
        drafts.installScannedFolder();
        drafts.assertScans("discovered");
        drafts.rememberScannedNotebook();
        drafts.assertScans("opened");
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/drafts/documents.csv", numLinesToSkip = 1)
    void resolvesLocalizedAndRedirectedLinuxDocuments(String label, String config, String expected) throws Exception {
        Path documents = drafts().linuxDocuments(config);
        assertEquals(workspace.resolve(expected), documents);
    }
}
