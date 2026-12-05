package org.dustyroom.notes.fe.settings;

import java.awt.BorderLayout;
import java.util.List;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.models.i18n.Language;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class TranslationEditorFixture {
    private final TranslationEditor editor;
    private final JList<?> labels;
    private final JTextArea value;
    private final List<String> keys = List.copyOf(I18n.english().messages().keySet());

    TranslationEditorFixture(Language original) {
        editor = new TranslationEditor(original);
        labels = (JList<?>) ((JScrollPane) editor.getLeftComponent()).getViewport().getView();
        JPanel fields = (JPanel) editor.getRightComponent();
        JPanel translated = (JPanel) fields.getComponent(1);
        BorderLayout layout = (BorderLayout) translated.getLayout();
        JScrollPane scroll = (JScrollPane) layout.getLayoutComponent(BorderLayout.CENTER);
        value = (JTextArea) scroll.getViewport().getView();
    }

    void select(String key, String expected) {
        int index = keys.indexOf(key);
        assertTrue(index >= 0, key);
        labels.setSelectedIndex(index);
        assertEquals(expected, value.getText(), key);
    }

    void edit(String text) {
        value.setText(text);
    }

    Language draft() {
        return editor.translation();
    }
}
