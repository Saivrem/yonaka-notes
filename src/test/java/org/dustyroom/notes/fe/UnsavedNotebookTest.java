package org.dustyroom.notes.fe;

import java.awt.Color;
import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UnsavedNotebookTest extends FileWorkflowBase {
    @Test
    void cancelledActionsKeepInkAndDiscardCreatesACleanNotebook() throws Exception {
        FileSession editor = editor();
        editor.launchWithInk();
        Edt.run(() -> editor.clickFile(0, "New Notebook"));
        Edt.run(editor.files::requestQuit);
        Edt.run(() -> editor.clickFile(1, "Open…"));
        assertEquals(2, editor.prompts);
        editor.chooseSource("another.tif");
        Edt.run(() -> editor.clickFile(1, "Open…"));
        assertEquals(3, editor.prompts);

        editor.decision = SaveDecision.SAVE;
        Edt.run(editor.files::requestQuit);
        assertEquals(1L, editor.quit.getCount());
        editor.assertInk(Color.BLACK.getRGB(), true);

        editor.decision = SaveDecision.DISCARD;
        Edt.run(() -> editor.clickFile(0, "New Notebook"));
        editor.assertInk(0, false);
        Edt.run(editor.files::requestQuit);
        editor.awaitQuit();
        assertEquals(5, editor.prompts);
    }

    @Test
    void quitWaitsForSuccessfulSaveAndCanRetryAfterFailure() throws Exception {
        FileSession editor = editor();
        editor.launchWithInk();
        editor.decision = SaveDecision.SAVE;
        editor.chooseDestination("missing/failed.tif");
        editor.busy(editor.files::requestQuit, true);
        assertEquals(1L, editor.quit.getCount());
        editor.assertInk(Color.BLACK.getRGB(), true);
        assertNotNull(editor.error);

        editor.chooseDestination("retry.tif");
        editor.busy(editor.files::requestQuit, true);
        editor.awaitQuit();
        editor.assertSavedInk();
    }

    @Test
    void repeatedQuitDuringConfirmationAndCleanupIsIgnored() throws Exception {
        FileSession editor = editor();
        editor.launchWithInk();
        editor.repeatQuit = true;
        Edt.run(editor.files::requestQuit);
        assertEquals(1, editor.prompts);
        assertTrue(Edt.call(editor.files::isEnabled));
        editor.assertInk(Color.BLACK.getRGB(), true);

        editor.decision = SaveDecision.DISCARD;
        Edt.run(() -> {
            editor.files.requestQuit();
            editor.files.requestQuit();
            assertFalse(editor.files.isEnabled());
        });
        editor.awaitQuit();
        assertEquals(2, editor.prompts);
    }

    @Test
    void failedOpenAfterDiscardKeepsNotebookModified() throws Exception {
        FileSession editor = editor();
        editor.launchWithInk();
        editor.decision = SaveDecision.DISCARD;
        editor.chooseSource("missing.tif");
        editor.busy(() -> editor.clickFile(1, "Open…"), true);
        editor.assertInk(Color.BLACK.getRGB(), true);
        assertNotNull(editor.error);
    }
}
