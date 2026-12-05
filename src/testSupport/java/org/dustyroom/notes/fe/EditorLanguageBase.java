package org.dustyroom.notes.fe;

import java.io.IOException;
import java.util.Map;
import javax.swing.JRootPane;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.fe.i18n.UiText;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.editor.Edt;
import org.dustyroom.notes.support.languages.Labels;
import org.dustyroom.notes.support.languages.TranslatedNotebook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.parallel.Isolated;

import static org.dustyroom.notes.support.FixtureFiles.LANGUAGES;

@Isolated("Switches the application language and refreshes open Swing controls")
abstract class EditorLanguageBase extends EditorTestBase {
    private String previous;
    private Map<String, Labels> labels;

    @BeforeEach
    final void prepareLabels() throws IOException {
        previous = I18n.language().getId();
        labels = LANGUAGES.jsonMap("editor/labels.json", Labels.class);
    }

    final TranslatedNotebook openIn(String language) {
        I18n.select(language);
        JRootPane root = new JRootPane();
        installEditor(root);
        PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
        own(canvas.getNotebook());
        PenToolbar toolbar = EditorComponents.find(root, PenToolbar.class);
        return new TranslatedNotebook(root, toolbar, canvas::getNotebook, canvas.undo, labels.get(language));
    }

    final Labels labels(String language) {
        return labels.get(language);
    }

    @AfterEach
    final void restoreLabels() throws Exception {
        Edt.run(() -> {
            I18n.select(previous);
            UiText.refresh();
        });
    }
}
