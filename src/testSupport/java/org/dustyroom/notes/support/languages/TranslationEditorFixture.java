package org.dustyroom.notes.support.languages;

import java.awt.BorderLayout;
import java.util.List;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import org.dustyroom.notes.be.i18n.I18n;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public final class TranslationEditorFixture {
    private final JList<?> labels;
    private final JTextArea value;
    private final List<String> keys = List.copyOf(I18n.english().getMessages().keySet());

    public TranslationEditorFixture(JSplitPane editor) {
        labels = (JList<?>) ((JScrollPane) editor.getLeftComponent()).getViewport().getView();
        JPanel fields = (JPanel) editor.getRightComponent();
        JPanel translated = (JPanel) fields.getComponent(1);
        BorderLayout layout = (BorderLayout) translated.getLayout();
        JScrollPane scroll = (JScrollPane) layout.getLayoutComponent(BorderLayout.CENTER);
        value = (JTextArea) scroll.getViewport().getView();
    }

    public void select(String key, String expected) {
        int index = keys.indexOf(key);
        assertTrue(index >= 0, key);
        labels.setSelectedIndex(index);
        assertEquals(expected, value.getText(), key);
    }

    public void edit(String text) {
        value.setText(text);
    }
}
