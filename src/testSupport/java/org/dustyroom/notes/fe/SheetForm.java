package org.dustyroom.notes.fe;

import java.awt.Component;
import java.io.IOException;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTextField;
import org.dustyroom.notes.support.FixtureFiles;
import org.dustyroom.notes.support.editor.SheetFormState;
import org.dustyroom.notes.support.editor.EditorComponents;

final class SheetForm {
    private final SheetSizeDialog panel = new SheetSizeDialog();
    private final JComboBox<?> formats = EditorComponents.find(panel, JComboBox.class);
    private final AbstractButton portrait = EditorComponents.button(panel, "Portrait");
    private final AbstractButton landscape = EditorComponents.button(panel, "Landscape");
    private final JTextField width = field("Width, mm", JTextField.class);
    private final JTextField height = field("Height, mm", JTextField.class);
    private final JTextField dpi = field("Resolution, DPI", JTextField.class);
    private final JLabel preview = field("Raster", JLabel.class);

    void landscapeAt(String resolution) {
        dpi.setText(resolution);
        landscape.doClick(0);
    }

    void format(String name) {
        formats.setSelectedItem(name);
    }

    void dimensions(String millimetresWide, String millimetresHigh) {
        width.setText(millimetresWide);
        height.setText(millimetresHigh);
    }

    void portrait() {
        portrait.doClick(0);
    }

    void assertState(String name) throws IOException {
        SheetFormState state = new SheetFormState(width.getText(), height.getText(), dpi.getText(), preview.getText(),
                portrait.isSelected(), landscape.isSelected(), portrait.isEnabled(), landscape.isEnabled(),
                width.isEditable(), height.isEditable());
        FixtureFiles.ROOT.assertByExpected("sheet-size/" + name + ".json", SheetFormState.class, state);
    }

    private <T extends Component> T field(String name, Class<T> type) {
        for (Component child : panel.getComponents()) {
            if (child instanceof JLabel label && name.equals(label.getText())) {
                return type.cast(label.getLabelFor());
            }
        }
        throw new AssertionError(name);
    }
}
