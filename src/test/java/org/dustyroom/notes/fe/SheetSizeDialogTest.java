package org.dustyroom.notes.fe;

import java.awt.Component;
import java.util.List;
import javax.swing.*;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SheetSizeDialogTest {
    @Test
    void orientationUpdatesPresetDimensionsAndPreviewWhileCustomSizeStaysEditable() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            SheetSizeDialog form = new SheetSizeDialog();
            JComboBox<?> format = EditorComponents.find(form, JComboBox.class);
            AbstractButton portrait = EditorComponents.button(form, "Portrait");
            AbstractButton landscape = EditorComponents.button(form, "Landscape");
            JTextField width = (JTextField) field(form, "Width, mm");
            JTextField height = (JTextField) field(form, "Height, mm");
            JTextField dpi = (JTextField) field(form, "Resolution, DPI");
            JLabel preview = (JLabel) field(form, "Raster");
            assertTrue(portrait.isSelected());
            assertFalse(landscape.isSelected());
            assertEquals("2480 × 3508 px", preview.getText());

            dpi.setText("100");
            landscape.doClick(0);
            assertFalse(portrait.isSelected());
            assertTrue(landscape.isSelected());
            for (List<String> sample : List.of(List.of("A4", "297", "210", "1169 × 827 px"),
                    List.of("A5", "210", "148", "827 × 583 px"),
                    List.of("Letter", "279.4", "215.9", "1100 × 850 px"))) {
                format.setSelectedItem(sample.getFirst());
                assertEquals(sample.get(1), width.getText());
                assertEquals(sample.get(2), height.getText());
                assertEquals(sample.get(3), preview.getText());
                assertEquals("100", dpi.getText());
                assertFalse(width.isEditable());
                assertFalse(height.isEditable());
            }

            format.setSelectedItem("Custom size");
            assertFalse(portrait.isEnabled());
            assertFalse(landscape.isEnabled());
            assertTrue(width.isEditable());
            assertTrue(height.isEditable());
            width.setText("50.8");
            height.setText("25.4");
            assertEquals("200 × 100 px", preview.getText());
            format.setSelectedItem("Letter");
            assertTrue(portrait.isEnabled());
            assertTrue(landscape.isEnabled());
            portrait.doClick(0);
            assertTrue(portrait.isSelected());
            assertFalse(landscape.isSelected());
            assertEquals("850 × 1100 px", preview.getText());
        });
    }

    private static Component field(SheetSizeDialog form, String name) {
        for (Component component : form.getComponents()) {
            if (component instanceof JLabel label && name.equals(label.getText())) {
                return label.getLabelFor();
            }
        }
        throw new AssertionError(name);
    }
}
