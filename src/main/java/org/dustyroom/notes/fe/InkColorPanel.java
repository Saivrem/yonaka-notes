package org.dustyroom.notes.fe;

import java.awt.*;
import java.awt.event.KeyEvent;
import javax.swing.*;
import javax.swing.colorchooser.AbstractColorChooserPanel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.fe.i18n.UiText;

final class InkColorPanel extends AbstractColorChooserPanel {
    private final ColorWheel wheel = new ColorWheel(this::wheelChanged);
    private final JSlider brightness = new JSlider(0, 255);
    private final JTextField red = new JTextField(3);
    private final JTextField green = new JTextField(3);
    private final JTextField blue = new JTextField(3);
    private final JTextField hex = new JTextField(7);
    private final JLabel sample = new JLabel();
    private boolean updating;
    private boolean validInput = true;

    static Color choose(Component parent, Color initial) {
        JColorChooser chooser = new JColorChooser(initial);
        InkColorPanel panel = new InkColorPanel();
        chooser.setChooserPanels(new AbstractColorChooserPanel[]{panel});
        chooser.setPreviewPanel(new JPanel());

        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(parent), Dialog.ModalityType.APPLICATION_MODAL);
        UiText.bind(dialog, "title", window -> window.setTitle(I18n.text("ink.custom")));
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JButton ok = UiText.button("swing.OptionPane.okButtonText");
        JButton cancel = UiText.button("ui.cancel");
        Color[] result = {null};
        ok.addActionListener(event -> {
            result[0] = chooser.getColor();
            dialog.dispose();
        });
        cancel.addActionListener(event -> dialog.dispose());
        panel.addPropertyChangeListener("validInput", event -> ok.setEnabled(panel.validInput));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.TRAILING));
        actions.add(cancel);
        actions.add(ok);
        dialog.add(chooser);
        dialog.add(actions, BorderLayout.SOUTH);
        dialog.getRootPane().setDefaultButton(ok);
        dialog.getRootPane().registerKeyboardAction(event -> dialog.dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.pack();
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
        return result[0];
    }

    @Override
    protected void buildChooser() {
        setLayout(new BorderLayout(0, 6));
        setBorder(BorderFactory.createEmptyBorder(6, 12, 0, 12));
        add(wheel);
        JPanel inputs = new JPanel(new GridLayout(0, 1));
        JPanel light = new JPanel(new FlowLayout());
        field(light, "ink.brightness", brightness);
        inputs.add(light);
        JPanel rgb = new JPanel(new FlowLayout());
        field(rgb, "ink.r", red);
        field(rgb, "ink.g", green);
        field(rgb, "ink.b", blue);
        inputs.add(rgb);
        JPanel code = new JPanel(new FlowLayout());
        field(code, "ink.hex", hex);
        code.add(sample);
        inputs.add(code);
        add(inputs, BorderLayout.SOUTH);
        brightness.addChangeListener(event -> {
            if (!updating) {
                wheel.setBrightness(brightness.getValue() / 255f);
                wheelChanged();
            }
        });
    }

    private void field(JPanel row, String key, JComponent input) {
        JLabel label = UiText.label(key);
        label.setLabelFor(input);
        row.add(label);
        row.add(input);
        if (input instanceof JTextField text) {
            text.getDocument().addDocumentListener(new DocumentListener() {
                public void insertUpdate(DocumentEvent event) { edited(text); }
                public void removeUpdate(DocumentEvent event) { edited(text); }
                public void changedUpdate(DocumentEvent event) { edited(text); }
            });
        }
    }

    private void edited(JTextField source) {
        if (updating) {
            return;
        }
        Color color;
        try {
            if (source == hex) {
                String value = hex.getText();
                if (!value.matches("#?[0-9a-fA-F]{6}")) {
                    setValidInput(false);
                    return;
                }
                color = Color.decode(value.startsWith("#") ? value : "#" + value);
            } else {
                color = new Color(Integer.parseInt(red.getText()), Integer.parseInt(green.getText()),
                        Integer.parseInt(blue.getText()));
            }
        } catch (IllegalArgumentException invalid) {
            setValidInput(false);
            return;
        }
        synchronize(color, source, false);
    }

    private void setValidInput(boolean valid) {
        boolean old = validInput;
        validInput = valid;
        firePropertyChange("validInput", old, valid);
    }

    private void wheelChanged() {
        synchronize(wheel.color(), null, true);
    }

    private void synchronize(Color color, JTextField editing, boolean fromWheel) {
        updating = true;
        try {
            setValidInput(true);
            if (!fromWheel) {
                wheel.setColor(color);
            }
            sample.setIcon(new InkSwatch(color));
            brightness.setValue(Math.max(color.getRed(), Math.max(color.getGreen(), color.getBlue())));
            if (editing != red) {
                red.setText(Integer.toString(color.getRed()));
            }
            if (editing != green) {
                green.setText(Integer.toString(color.getGreen()));
            }
            if (editing != blue) {
                blue.setText(Integer.toString(color.getBlue()));
            }
            if (editing != hex) {
                hex.setText("#%06X".formatted(color.getRGB() & 0xffffff));
            }
            getColorSelectionModel().setSelectedColor(color);
        } finally {
            updating = false;
        }
    }

    @Override
    public void updateChooser() {
        if (!updating) {
            synchronize(getColorFromModel(), null, false);
        }
    }

    public String getDisplayName() { return I18n.text("ink.wheel"); }
    public Icon getSmallDisplayIcon() { return null; }
    public Icon getLargeDisplayIcon() { return null; }
}
