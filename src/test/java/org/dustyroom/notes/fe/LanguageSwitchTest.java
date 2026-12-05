package org.dustyroom.notes.fe;

import org.dustyroom.notes.support.editor.Edt;
import org.dustyroom.notes.support.languages.TranslatedNotebook;
import org.junit.jupiter.api.Test;

class LanguageSwitchTest extends EditorLanguageBase {
    @Test
    void switchesOpenNotebookLabelsWhileKeepingUnsavedInk() throws Exception {
        Edt.run(() -> {
            TranslatedNotebook editor = openIn("en-US");
            editor.switchTo("ru-RU", labels("ru-RU"));
            editor.switchTo("ja-JP", labels("ja-JP"));
            editor.clearAndUndo();
        });
    }
}
