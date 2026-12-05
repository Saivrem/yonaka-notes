package org.dustyroom.notes.fe;

import com.google.gson.reflect.TypeToken;
import java.util.Map;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.languages.TranslatedNotebook;
import org.dustyroom.notes.support.languages.TranslatedNotebook.Labels;
import org.dustyroom.notes.fe.i18n.UiText;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

import static org.dustyroom.notes.support.FixtureFiles.LANGUAGES;

@Isolated("Switches the application language and refreshes open Swing controls")
class LanguageSwitchTest extends EditorTestBase {
    @Test
    void switchesOpenNotebookLabelsWhileKeepingUnsavedInk() throws Exception {
        Map<String, Labels> labels = LANGUAGES.json("editor/labels.json", new TypeToken<Map<String, Labels>>() {});
        SwingUtilities.invokeAndWait(() -> {
            String previous = I18n.language().id();
            try {
                I18n.select("en-US");
                JRootPane root = new JRootPane();
                installEditor(root);
                PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
                TranslatedNotebook editor = new TranslatedNotebook(root, canvas::notebook, canvas.undo, labels.get("en-US"));
                editor.switchTo("ru-RU", labels.get("ru-RU"));
                editor.switchTo("ja-JP", labels.get("ja-JP"));
                editor.clearAndUndo();
            } finally {
                I18n.select(previous);
                UiText.refresh();
            }
        });
    }
}
