package org.dustyroom.notes.fe;

import java.awt.Color;
import java.nio.file.Path;
import java.util.UUID;
import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.*;

class NotebookDraftTest extends FileWorkflowBase {
    @Test
    void checkpointQuitRestoreAndDiscardThroughEditor() throws Exception {
        FileSession editor = editor();
        drafts().launch();
        drafts().assertDraft(false);
        drafts().checkpointInk();
        Edt.run(editor.files::requestQuit);
        editor.awaitQuit();
        assertEquals(0, editor.prompts);

        drafts().launch();
        editor.assertInk(Color.BLACK.getRGB(), false);
        drafts().cancelHome();
        drafts().assertDraft(true);
        editor.decision = SaveDecision.DISCARD;
        editor.chooseSource("missing.tif");
        editor.open();
        assertNotNull(editor.error);
        drafts().assertDraft(true);
        drafts().discardAtHome();
        drafts().assertDraft(false);
        assertEquals(3, editor.prompts);
    }

    @Test
    void restoredPagesSurviveNewCheckpointsAndFirstSave() throws Exception {
        drafts().prepareTwoPages();
        UUID original = drafts().restoreAndCheckpoint();
        drafts().launch();
        editor().save();
        assertNull(editor().error);
        drafts().assertDraft(false);
        drafts().assertSavedCheckpoint(original);
    }

    @Test
    void navigationInRestoredNotebookLeavesDraftUntouched() throws Exception {
        drafts().prepareTwoPages();
        drafts().launch();
        drafts().navigateWithoutCheckpoint();
    }

    @Test
    void successfulSaveKeepsDestinationWhenDraftCleanupFails() throws Exception {
        drafts().prepareDraft("home/red-ink.tif");
        drafts().launch();
        drafts().blockCleanup();
        drafts().saveAndCheckOpenedDestination();
        assertNotNull(editor().error);

        drafts().allowCleanup();
        editor().save();
        assertNull(editor().error);
        assertEquals(1, editor().saveDialogs);
        drafts().assertDraft(false);
    }

    @Test
    void scansOnlyTopLevelReadableTiffsAndKeepsOpenedPaths() throws Exception {
        drafts().installScannedFolder();
        drafts().assertScans("discovered");
        drafts().rememberScannedNotebook();
        drafts().assertScans("opened");
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/drafts/documents.csv", numLinesToSkip = 1)
    void resolvesLocalizedAndRedirectedLinuxDocuments(String label, String config, String expected) throws Exception {
        Path documents = drafts().linuxDocuments(config);
        assertEquals(workspace.resolve(expected), documents);
    }
}
