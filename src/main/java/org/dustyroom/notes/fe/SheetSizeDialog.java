package org.dustyroom.notes.fe;

import org.dustyroom.notes.be.i18n.I18n;
import java.awt.Component;
import java.awt.GridLayout;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import org.dustyroom.notes.be.models.SheetSize;
import org.dustyroom.notes.fe.i18n.UiText;

final class SheetSizeDialog extends JPanel {
    private final JComboBox<String> format = new JComboBox<>(new String[]{"A4", "A5", "Letter", I18n.text("size.custom")});
    private final JToggleButton portrait = new JToggleButton();
    private final JToggleButton landscape = new JToggleButton();
    private final JTextField width = new JTextField("210");
    private final JTextField height = new JTextField("297");
    private final JTextField dpi = new JTextField("300");
    private final JLabel preview = new JLabel();
    private final JButton create = new JButton(I18n.text("size.create"));
    private SheetSize size;

    SheetSizeDialog() {
        super(new GridLayout(0, 2, 8, 6));
        ButtonGroup orientation = new ButtonGroup();
        orientation.add(portrait);
        orientation.add(landscape);
        portrait.setSelected(true);
        UiText.text(portrait, "size.portrait");
        UiText.text(landscape, "size.landscape");
        JPanel buttons = new JPanel(new GridLayout(1, 2, 4, 0));
        buttons.add(portrait);
        buttons.add(landscape);
        field("size.format", format);
        field("size.orientation", buttons);
        field("size.width", width);
        field("size.height", height);
        field("size.dpi", dpi);
        field("size.raster", preview);
        DocumentListener listener = new DocumentListener() {
            public void insertUpdate(DocumentEvent event) { updatePreview(); }
            public void removeUpdate(DocumentEvent event) { updatePreview(); }
            public void changedUpdate(DocumentEvent event) { updatePreview(); }
        };
        width.getDocument().addDocumentListener(listener);
        height.getDocument().addDocumentListener(listener);
        dpi.getDocument().addDocumentListener(listener);
        portrait.addActionListener(event -> selectFormat());
        landscape.addActionListener(event -> selectFormat());
        format.addActionListener(event -> selectFormat());
        selectFormat();
    }

    private void field(String key, JComponent input) {
        JLabel label = UiText.label(key);
        label.setLabelFor(input);
        add(label);
        add(input);
    }

    private void selectFormat() {
        String[] dimensions = switch (format.getSelectedIndex()) {
            case 0 -> new String[]{"210", "297"};
            case 1 -> new String[]{"148", "210"};
            case 2 -> new String[]{"215.9", "279.4"};
            default -> null;
        };
        portrait.setEnabled(dimensions != null);
        landscape.setEnabled(dimensions != null);
        width.setEditable(dimensions == null);
        height.setEditable(dimensions == null);
        if (dimensions != null) {
            boolean horizontal = landscape.isSelected();
            width.setText(dimensions[horizontal ? 1 : 0]);
            height.setText(dimensions[horizontal ? 0 : 1]);
        }
        updatePreview();
    }

    private void updatePreview() {
        try {
            size = SheetSize.millimetres(Double.parseDouble(width.getText().strip().replace(',', '.')),
                    Double.parseDouble(height.getText().strip().replace(',', '.')), Integer.parseInt(dpi.getText().strip()));
            preview.setText(I18n.text("size.preview", size.width(), size.height()));
        } catch (NumberFormatException invalid) {
            size = null;
            preview.setText(I18n.text("size.invalid"));
        } catch (IllegalArgumentException invalid) {
            size = null;
            preview.setText(invalid.getMessage());
        }
        create.setEnabled(size != null);
    }

    static SheetSize choose(Component parent) {
        SheetSizeDialog form = new SheetSizeDialog();
        JOptionPane pane = new JOptionPane(form, JOptionPane.PLAIN_MESSAGE, JOptionPane.DEFAULT_OPTION,
                null, new Object[]{form.create, I18n.text("ui.cancel")}, form.create);
        form.create.addActionListener(event -> pane.setValue(form.create));
        JDialog dialog = pane.createDialog(parent, I18n.text("page.size"));
        try {
            dialog.setVisible(true);
            return pane.getValue() == form.create ? form.size : null;
        } finally {
            dialog.dispose();
        }
    }
}
