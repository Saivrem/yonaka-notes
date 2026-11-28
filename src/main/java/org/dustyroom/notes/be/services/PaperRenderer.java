package org.dustyroom.notes.be.services;

import java.awt.*;
import java.awt.image.BufferedImage;
import org.dustyroom.notes.be.models.Paper;

public final class PaperRenderer {
    private static final int SPACING = 24;
    private static final Color GUIDE = new Color(170, 190, 208);

    private PaperRenderer() {
    }

    public static void paint(Graphics2D graphics, BufferedImage ink, BufferedImage background, Paper paper, int width, int height) {
        if (background == null) {
            paintPaper(graphics, paper, width, height);
        } else {
            graphics.drawImage(background, 0, 0, width, height, null);
        }
        graphics.drawImage(ink, 0, 0, width, height, null);
    }

    public static BufferedImage fitImage(BufferedImage source, int width, int height) {
        BufferedImage paper = render(Paper.PLAIN, width, height);
        double scale = Math.min((double) width / source.getWidth(), (double) height / source.getHeight());
        int fittedWidth = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int fittedHeight = Math.max(1, (int) Math.round(source.getHeight() * scale));
        Graphics2D graphics = paper.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(source, (width - fittedWidth) / 2, (height - fittedHeight) / 2,
                    fittedWidth, fittedHeight, null);
        } finally {
            graphics.dispose();
        }
        return paper;
    }

    public static BufferedImage render(Paper paper, int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            paintPaper(graphics, paper, width, height);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private static void paintPaper(Graphics2D graphics, Paper paper, int width, int height) {
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, width, height);
        graphics.setColor(GUIDE);
        Rectangle clip = graphics.getClipBounds();
        int left = clip == null ? 0 : Math.max(0, clip.x / SPACING * SPACING);
        int top = clip == null ? 0 : Math.max(0, clip.y / SPACING * SPACING);
        int right = clip == null ? width : Math.min(width, clip.x + clip.width);
        int bottom = clip == null ? height : Math.min(height, clip.y + clip.height);
        if (paper == Paper.GRID || paper == Paper.RULED) {
            for (int y = top; y < bottom; y += SPACING) {
                graphics.drawLine(left, y, right - 1, y);
            }
        }
        if (paper == Paper.GRID) {
            for (int x = left; x < right; x += SPACING) {
                graphics.drawLine(x, top, x, bottom - 1);
            }
        }
        if (paper == Paper.DOTS) {
            for (int y = top; y < bottom; y += SPACING) {
                for (int x = left; x < right; x += SPACING) {
                    graphics.fillRect(x, y, 2, 2);
                }
            }
        }
    }
}
