package org.dustyroom.notes.fe;

import org.dustyroom.notes.be.i18n.I18n;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.text.ParseException;
import javax.swing.*;
import org.dustyroom.notes.be.models.ImagePlacement;

final class ImageAdjustment extends JPanel {
    private final JSpinner x;
    private final JSpinner y;
    private final JSpinner scale;
    private final JSpinner opacity;

    ImageAdjustment(BufferedImage source, BufferedImage ink, ImagePlacement initial) {
        super(new BorderLayout(4, 4));
        JPanel controls = new JPanel(new FlowLayout());
        x = field(controls, "X", initial.getX(), Integer.MIN_VALUE, Integer.MAX_VALUE);
        y = field(controls, "Y", initial.getY(), Integer.MIN_VALUE, Integer.MAX_VALUE);
        scale = field(controls, I18n.text("image.scale"), initial.getScale(), 1, 1600);
        opacity = field(controls, I18n.text("ink.percent"), initial.getOpacity(), 0, 100);
        PlacementPreview preview = new PlacementPreview(this, source, ink);
        for (JSpinner field : new JSpinner[]{x, y, scale, opacity}) {
            field.addChangeListener(event -> preview.repaint());
        }
        add(preview, BorderLayout.CENTER);
        add(controls, BorderLayout.SOUTH);
    }

    static ImagePlacement choose(Component parent, BufferedImage source, BufferedImage ink, ImagePlacement initial) {
        ImageAdjustment editor = new ImageAdjustment(source, ink, initial);
        String[] actions = {I18n.text("ui.apply"), I18n.text("ui.cancel")};
        while (JOptionPane.showOptionDialog(parent, editor, I18n.text("image.adjust"), JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, actions, actions[0]) == 0) {
            try {
                for (JSpinner field : new JSpinner[]{editor.x, editor.y, editor.scale, editor.opacity}) {
                    field.commitEdit();
                }
                return editor.getPlacement();
            } catch (ParseException invalid) {
                JOptionPane.showMessageDialog(parent, I18n.text("image.invalid"));
            }
        }
        return null;
    }

    private static JSpinner field(JPanel controls, String name, int value, int min, int max) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(value, min, max, 1));
        ((JSpinner.DefaultEditor) spinner.getEditor()).getTextField().setColumns(5);
        JLabel label = new JLabel(name);
        label.setLabelFor(spinner);
        controls.add(label);
        controls.add(spinner);
        return spinner;
    }

    ImagePlacement getPlacement() {
        return new ImagePlacement((int) x.getValue(), (int) y.getValue(), (int) scale.getValue(), (int) opacity.getValue());
    }

    void setPosition(int left, int top) {
        x.setValue(left);
        y.setValue(top);
    }
}
