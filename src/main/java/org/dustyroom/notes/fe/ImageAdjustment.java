package org.dustyroom.notes.fe;

import org.dustyroom.notes.be.i18n.I18n;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.text.ParseException;
import javax.swing.*;
import org.dustyroom.notes.be.models.ImagePlacement;
import org.dustyroom.notes.be.services.PaperRenderer;

final class ImageAdjustment extends JPanel {
    private final JSpinner x;
    private final JSpinner y;
    private final JSpinner scale;
    private final JSpinner opacity;

    ImageAdjustment(BufferedImage source, BufferedImage ink, ImagePlacement initial) {
        super(new BorderLayout(4, 4));
        JPanel controls = new JPanel(new FlowLayout());
        x = field(controls, "X", initial.x(), Integer.MIN_VALUE, Integer.MAX_VALUE);
        y = field(controls, "Y", initial.y(), Integer.MIN_VALUE, Integer.MAX_VALUE);
        scale = field(controls, I18n.text("image.scale"), initial.scale(), 1, 1600);
        opacity = field(controls, I18n.text("ink.percent"), initial.opacity(), 0, 100);
        Preview preview = new Preview(source, ink);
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
                return editor.placement();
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

    ImagePlacement placement() {
        return new ImagePlacement((int) x.getValue(), (int) y.getValue(), (int) scale.getValue(), (int) opacity.getValue());
    }

    private final class Preview extends JPanel {
        private final BufferedImage source;
        private final BufferedImage ink;

        Preview(BufferedImage source, BufferedImage ink) {
            this.source = source;
            this.ink = ink;
            setPreferredSize(new Dimension(520, 310));
            setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
            setToolTipText(I18n.text("image.drag"));
            MouseAdapter drag = new MouseAdapter() {
                private Point anchor;
                private ImagePlacement start;

                @Override
                public void mousePressed(MouseEvent event) {
                    if (SwingUtilities.isLeftMouseButton(event) && sheet().contains(event.getPoint())) {
                        anchor = event.getPoint();
                        start = placement();
                    }
                }

                @Override
                public void mouseDragged(MouseEvent event) {
                    if (anchor != null) {
                        Rectangle sheet = sheet();
                        x.setValue(Math.clamp(start.x() + Math.round((event.getX() - anchor.x) * (double) ink.getWidth() / sheet.width),
                                Integer.MIN_VALUE, Integer.MAX_VALUE));
                        y.setValue(Math.clamp(start.y() + Math.round((event.getY() - anchor.y) * (double) ink.getHeight() / sheet.height),
                                Integer.MIN_VALUE, Integer.MAX_VALUE));
                    }
                }

                @Override
                public void mouseReleased(MouseEvent event) {
                    anchor = null;
                }
            };
            addMouseListener(drag);
            addMouseMotionListener(drag);
        }

        private Rectangle sheet() {
            double fit = Math.min((getWidth() - 8.0) / ink.getWidth(), (getHeight() - 8.0) / ink.getHeight());
            int width = Math.max(1, (int) Math.round(ink.getWidth() * fit));
            int height = Math.max(1, (int) Math.round(ink.getHeight() * fit));
            return new Rectangle((getWidth() - width) / 2, (getHeight() - height) / 2, width, height);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Rectangle sheet = sheet();
            Graphics2D layers = (Graphics2D) graphics.create(sheet.x, sheet.y, sheet.width, sheet.height);
            try {
                SheetDisplay.paint(layers, sheet.width, sheet.height, display -> {
                    display.scale((double) sheet.width / ink.getWidth(), (double) sheet.height / ink.getHeight());
                    PaperRenderer.paintImage(display, source, ink.getWidth(), ink.getHeight(), placement());
                    display.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    display.drawImage(ink, 0, 0, null);
                });
            } finally {
                layers.dispose();
            }
        }
    }
}
