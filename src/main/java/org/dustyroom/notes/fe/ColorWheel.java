package org.dustyroom.notes.fe;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.fe.i18n.UiText;

final class ColorWheel extends JPanel {
    private static final int SIZE = 200;
    private final Runnable changed;
    private BufferedImage disc;
    private float hue;
    private float saturation;
    private float brightness = 1;

    ColorWheel(Runnable changed) {
        this.changed = changed;
        setPreferredSize(new Dimension(SIZE + 12, SIZE + 12));
        UiText.accessible(this, "ink.wheel");
        UiText.tooltip(this, "ink.wheel");
        enableEvents(AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK);
    }

    @Override
    protected void processMouseEvent(MouseEvent event) {
        if (event.getID() == MouseEvent.MOUSE_PRESSED && SwingUtilities.isLeftMouseButton(event)) {
            pick(event.getPoint());
        }
        super.processMouseEvent(event);
    }

    @Override
    protected void processMouseMotionEvent(MouseEvent event) {
        if (event.getID() == MouseEvent.MOUSE_DRAGGED && (event.getModifiersEx() & MouseEvent.BUTTON1_DOWN_MASK) != 0) {
            pick(event.getPoint());
        }
        super.processMouseMotionEvent(event);
    }

    private void pick(Point point) {
        double dx = point.x - getWidth() / 2.0;
        double dy = getHeight() / 2.0 - point.y;
        if (brightness == 0) {
            brightness = 1;
        }
        hue = (float) (Math.atan2(dy, dx) / (2 * Math.PI));
        saturation = (float) Math.min(1, Math.hypot(dx, dy) / (SIZE / 2.0));
        repaint();
        changed.run();
    }

    void setColor(Color color) {
        float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
        if (hsb[1] > 0) {
            hue = hsb[0];
        }
        if (hsb[2] > 0) {
            saturation = hsb[1];
        }
        setBrightness(hsb[2]);
    }

    void setBrightness(float value) {
        brightness = value;
        repaint();
    }

    Color getColor() {
        return Color.getHSBColor(hue, saturation, brightness);
    }

    private BufferedImage renderDisc() {
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                double dx = x + 0.5 - SIZE / 2.0;
                double dy = SIZE / 2.0 - y - 0.5;
                double radius = Math.hypot(dx, dy);
                double coverage = Math.clamp(SIZE / 2.0 + 0.5 - radius, 0, 1);
                if (coverage > 0) {
                    float angle = (float) (Math.atan2(dy, dx) / (2 * Math.PI));
                    int rgb = Color.HSBtoRGB(angle, (float) Math.min(1, radius / (SIZE / 2.0)), 1);
                    image.setRGB(x, y, ((int) Math.round(255 * coverage) << 24) | (rgb & 0xffffff));
                }
            }
        }
        return image;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (disc == null) {
            disc = renderDisc();
        }
        int cx = getWidth() / 2;
        int cy = getHeight() / 2;
        Graphics2D pen = (Graphics2D) graphics.create();
        try {
            pen.drawImage(disc, cx - SIZE / 2, cy - SIZE / 2, null);
            pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double angle = hue * 2 * Math.PI;
            int x = cx + (int) Math.round(Math.cos(angle) * saturation * SIZE / 2);
            int y = cy - (int) Math.round(Math.sin(angle) * saturation * SIZE / 2);
            pen.setColor(Color.BLACK);
            pen.drawOval(x - 5, y - 5, 10, 10);
            pen.setColor(Color.WHITE);
            pen.drawOval(x - 4, y - 4, 8, 8);
        } finally {
            pen.dispose();
        }
    }
}
