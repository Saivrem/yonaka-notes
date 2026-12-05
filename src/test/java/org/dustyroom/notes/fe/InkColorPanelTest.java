package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.colorchooser.AbstractColorChooserPanel;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.fe.i18n.UiText;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

import static org.junit.jupiter.api.Assertions.*;

@Isolated("Changes the application language while checking editor controls")
class InkColorPanelTest extends EditorTestBase {
    @Test
    void synchronizesWheelBrightnessChannelsAndHexWithoutApplyingPartialInput() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JColorChooser chooser = new JColorChooser(Color.BLACK);
            InkColorPanel panel = new InkColorPanel();
            chooser.setChooserPanels(new AbstractColorChooserPanel[]{panel});
            List<JTextField> fields = new ArrayList<>();
            collectFields(panel, fields);
            JTextField red = fields.getFirst();
            JTextField hex = fields.getLast();
            assertEquals("#000000", hex.getText());
            hex.setText("#12ab34");
            assertEquals(new Color(0x12ab34), chooser.getColor());
            assertEquals("18", red.getText());
            red.setText("256");
            assertEquals(new Color(0x12ab34), chooser.getColor());
            red.setText("255");
            assertEquals("#FFAB34", hex.getText());
            hex.setText("ffff");
            assertEquals(new Color(0xffab34), chooser.getColor());
            hex.setText("000000");
            ColorWheel wheel = EditorComponents.find(panel, ColorWheel.class);
            wheel.setSize(wheel.getPreferredSize());
            wheel.dispatchEvent(new MouseEvent(wheel, MouseEvent.MOUSE_PRESSED, 0, 0,
                    wheel.getWidth() - 6, wheel.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
            assertEquals(Color.RED, chooser.getColor());
            JSlider brightness = EditorComponents.find(panel, JSlider.class);
            brightness.setValue(128);
            assertEquals("#800000", hex.getText());
            assertEquals("128", red.getText());
            brightness.setValue(0);
            brightness.setValue(255);
            assertEquals(Color.RED, chooser.getColor());
        });
    }

    private static void collectFields(Container parent, List<JTextField> fields) {
        for (Component component : parent.getComponents()) {
            if (component instanceof JTextField field) {
                fields.add(field);
            } else if (component instanceof Container child) {
                collectFields(child, fields);
            }
        }
    }

    @Test
    void swatchBetweenWidthAndClearTracksTheToolMenuAndLanguage() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            installEditor(root);
            WidthSlider width = EditorComponents.find(root, WidthSlider.class);
            Container tools = width.getParent();
            int index = tools.getComponentZOrder(width);
            JButton color = (JButton) tools.getComponent(index + 1);
            assertEquals("Clear page ink", ((JButton) tools.getComponent(index + 2)).getToolTipText());
            EditorComponents.button(root, "Red").doClick(0);
            assertEquals(new InkSwatch(new Color(0x9f423a)), color.getIcon());
            EditorComponents.button(root, "Eraser").doClick(0);
            assertFalse(color.isEnabled());
            EditorComponents.button(root, "Selection").doClick(0);
            assertFalse(color.isEnabled());
            EditorComponents.button(root, "Pen").doClick(0);
            assertTrue(color.isEnabled());
            try {
                for (String language : List.of("en-US", "ru-RU", "ja-JP")) {
                    I18n.select(language);
                    UiText.refresh();
                    String name = I18n.text("ink.currentColor", "#9F423A");
                    assertEquals(name, color.getToolTipText());
                    assertEquals(name, color.getAccessibleContext().getAccessibleName());
                }
            } finally {
                I18n.select("en-US");
                UiText.refresh();
            }
        });
    }
}
