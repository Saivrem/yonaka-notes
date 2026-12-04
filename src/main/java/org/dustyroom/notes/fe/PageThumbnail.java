package org.dustyroom.notes.fe;

import java.awt.*;
import java.awt.image.BufferedImage;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.UIManager;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.services.PaperRenderer;

final class PageThumbnail implements Icon {
    static final int SIZE = 84;
    private static final int PIXEL_SCALE = 2;
    private final BufferedImage paper;
    private final BufferedImage composite;
    private BufferedImage dark;
    private Color lastPaper;

    PageThumbnail(BufferedImage ink, BufferedImage background, Paper preset, int density) {
        double scale = (double) SIZE / Math.max(ink.getWidth(), ink.getHeight());
        int width = Math.max(1, (int) Math.round(ink.getWidth() * scale)) * PIXEL_SCALE;
        int height = Math.max(1, (int) Math.round(ink.getHeight() * scale)) * PIXEL_SCALE;
        paper = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = paper.createGraphics();
        try {
            if (background == null) {
                graphics.scale((double) width / ink.getWidth(), (double) height / ink.getHeight());
                graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                PaperRenderer.paintBackground(graphics, null, preset, ink.getWidth(), ink.getHeight(), density);
            } else {
                paintLayer(graphics, background, width, height);
            }
        } finally {
            graphics.dispose();
        }
        composite = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        updateInk(ink, ink.getRaster().getBounds());
    }

    void updateInk(BufferedImage ink, Rectangle dirty) {
        Rectangle source = dirty.intersection(ink.getRaster().getBounds());
        if (source.isEmpty()) {
            return;
        }
        // Include each thumbnail pixel touched by the stroke and its whole source footprint.
        double sx = (double) composite.getWidth() / ink.getWidth();
        double sy = (double) composite.getHeight() / ink.getHeight();
        int left = (int) Math.floor(source.x * sx);
        int top = (int) Math.floor(source.y * sy);
        int right = Math.min(composite.getWidth(), (int) Math.ceil(source.getMaxX() * sx));
        int bottom = Math.min(composite.getHeight(), (int) Math.ceil(source.getMaxY() * sy));
        int x = (int) Math.floor(left / sx);
        int y = (int) Math.floor(top / sy);
        int endX = Math.min(ink.getWidth(), (int) Math.ceil(right / sx));
        int endY = Math.min(ink.getHeight(), (int) Math.ceil(bottom / sy));
        BufferedImage region = ink.getSubimage(x, y, endX - x, endY - y);
        Graphics2D graphics = composite.createGraphics();
        try {
            graphics.clipRect(left, top, right - left, bottom - top);
            graphics.drawImage(paper, 0, 0, null);
            graphics.translate(left, top);
            paintLayer(graphics, region, right - left, bottom - top);
        } finally {
            graphics.dispose();
        }
        dark = null;
    }

    private static void paintLayer(Graphics2D graphics, BufferedImage layer, int width, int height) {
        if (layer.getWidth() <= width && layer.getHeight() <= height) {
            graphics.drawImage(layer, 0, 0, width, height, null);
        } else {
            Image reduced = layer.getScaledInstance(width, height, Image.SCALE_AREA_AVERAGING);
            new ImageIcon(reduced).paintIcon(null, graphics, 0, 0);
        }
    }

    public int getIconWidth() { return composite.getWidth() / PIXEL_SCALE; }
    public int getIconHeight() { return composite.getHeight() / PIXEL_SCALE; }

    @Override
    public void paintIcon(Component component, Graphics target, int x, int y) {
        Color paperColor = UIManager.getColor("Notes.darkPaper");
        BufferedImage image = composite;
        if (paperColor != null) {
            if (dark == null || !paperColor.equals(lastPaper)) {
                dark = new BufferedImage(composite.getWidth(), composite.getHeight(), BufferedImage.TYPE_INT_RGB);
                dark.setData(composite.getRaster());
                SheetDisplay.tint(dark, paperColor);
                lastPaper = paperColor;
            }
            image = dark;
        }
        Graphics2D graphics = (Graphics2D) target.create();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(image, x, y, getIconWidth(), getIconHeight(), null);
        } finally {
            graphics.dispose();
        }
    }
}
