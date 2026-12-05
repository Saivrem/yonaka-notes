package org.dustyroom.notes.fe;

import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.*;

@Isolated("Changes the application language while checking editor controls")
class FileShortcutTest extends FileWorkflowBase {
    @ParameterizedTest(name = "{0}")
    @MethodSource("org.dustyroom.notes.support.languages.ShippedCatalogs#index")
    void fileAcceleratorsStayDistinctAcrossLanguages(String catalog) throws Exception {
        editor().launch();
        ShortcutSteps.assertBindings(editor(), catalog);
    }

    @Test
    void newShortcutHonorsCancellationAndBusyState() throws Exception {
        FileSession editor = editor();
        editor.launchWithInk();
        Notebook original = Edt.call(editor.page::getNotebook);
        ShortcutSteps.pressNew(editor);
        assertEquals(1, editor.prompts);
        assertSame(original, Edt.call(editor.page::getNotebook));
        assertTrue(original.isModified());

        editor.disableCommands();
        ShortcutSteps.pressNew(editor);
        assertEquals(1, editor.prompts);
        assertSame(original, Edt.call(editor.page::getNotebook));
    }
}
