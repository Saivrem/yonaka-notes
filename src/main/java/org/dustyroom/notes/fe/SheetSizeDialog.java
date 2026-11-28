package org.dustyroom.notes.fe;

import org.dustyroom.notes.be.i18n.I18n;
import java.awt.Component;
import java.awt.GridLayout;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import org.dustyroom.notes.be.models.SheetSize;

final class SheetSizeDialog extends JPanel {
    private final JComboBox<String> format = new JComboBox<>(new String[]{"A4", "A5", "Letter", I18n.text("size.custom")});
    private final JTextField width = new JTextField("210");
    private final JTextField height = new JTextField("297");
    private final JTextField dpi = new JTextField("300");
    private final JLabel preview = new JLabel();
    private final JButton create = new JButton(I18n.text("size.create"));
    private SheetSize size;

    SheetSizeDialog() {
        super(new GridLayout(0, 2, 8, 6));
        field(I18n.text("size.format"), format);
        field(I18n.text("size.width"), width);
        field(I18n.text("size.height"), height);
        field(I18n.text("size.dpi"), dpi);
        field(I18n.text("size.raster"), preview);
        DocumentListener listener = new DocumentListener() {
            public void insertUpdate(DocumentEvent event) { updatePreview(); }
            public void removeUpdate(DocumentEvent event) { updatePreview(); }
            public void changedUpdate(DocumentEvent event) { updatePreview(); }
        };
        width.getDocument().addDocumentListener(listener);
        height.getDocument().addDocumentListener(listener);
        dpi.getDocument().addDocumentListener(listener);
        format.addActionListener(event -> selectFormat());
        selectFormat();
    }

    private void field(String name, JComponent input) {
        JLabel label = new JLabel(name);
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
        width.setEditable(dimensions == null);
        height.setEditable(dimensions == null);
        if (dimensions != null) {
            width.setText(dimensions[0]);
            height.setText(dimensions[1]);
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
