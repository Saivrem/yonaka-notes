package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.io.IOException;
import javax.swing.*;
import javax.swing.colorchooser.AbstractColorChooserPanel;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.fe.i18n.UiText;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.FixtureFiles;

import static org.junit.jupiter.api.Assertions.*;

final class ColorPanelFixture {
    private final JColorChooser chooser = new JColorChooser(Color.BLACK);
    private final InkColorPanel panel = new InkColorPanel();
    private final List<JTextField> fields = new ArrayList<>();

    private final Map<String, String> entries;
    private final Map<String, List<String>> expected;

    ColorPanelFixture() throws IOException {
        entries = FixtureFiles.ROOT.jsonMap("editor/color/entries.json", String.class);
        expected = FixtureFiles.ROOT.jsonListMap("editor/color/fields.json", String.class);
        chooser.setChooserPanels(new AbstractColorChooserPanel[]{panel});
        collectFields(panel);
    }

    private void collectFields(Container parent) {
        for (Component component : parent.getComponents()) {
            if (component instanceof JTextField field) {
                fields.add(field);
            } else if (component instanceof Container child) {
                collectFields(child);
            }
        }
    }

    void editHex(String entry) {
        fields.getLast().setText(entries.get(entry));
    }

    void editRed(String entry) {
        fields.getFirst().setText(entries.get(entry));
    }

    void pickRedOnWheel() {
        ColorWheel wheel = EditorComponents.find(panel, ColorWheel.class);
        wheel.setSize(wheel.getPreferredSize());
        wheel.dispatchEvent(new MouseEvent(wheel, MouseEvent.MOUSE_PRESSED, 0, 0,
                wheel.getWidth() - 6, wheel.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
    }

    void setBrightness(int value) {
        EditorComponents.find(panel, JSlider.class).setValue(value);
    }

    void assertState(String state) {
        List<String> actual = List.of("#%06X".formatted(chooser.getColor().getRGB() & 0xffffff),
                fields.getFirst().getText(), fields.getLast().getText());
        assertEquals(expected.get(state), actual, state);
    }

    static JButton assertSwatchPlacement(CanvasFixture canvas) {
        WidthSlider width = EditorComponents.find(canvas.getRoot(), WidthSlider.class);
        Container tools = width.getParent();
        int position = tools.getComponentZOrder(width);
        assertEquals("Select and move ink", ((JToggleButton) tools.getComponent(position + 2)).getToolTipText());
        assertEquals("Clear page ink", ((JButton) tools.getComponent(position + 3)).getToolTipText());
        return (JButton) tools.getComponent(position + 1);
    }

    static void assertLocalizedSwatch(JButton swatch, String language, String label) {
        String previous = I18n.language().getId();
        try {
            I18n.select(language);
            UiText.refresh();
            assertEquals(label, swatch.getToolTipText());
            assertEquals(label, swatch.getAccessibleContext().getAccessibleName());
        } finally {
            I18n.select(previous);
            UiText.refresh();
        }
    }
}
