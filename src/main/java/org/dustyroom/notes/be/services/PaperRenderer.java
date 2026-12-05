package org.dustyroom.notes.be.services;

import java.awt.*;
import java.awt.image.BufferedImage;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.ImagePlacement;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class PaperRenderer {
    private static final int SPACING = 24;
    private static final Color GUIDE = new Color(170, 190, 208);

    public static void paint(Graphics2D graphics, BufferedImage ink, BufferedImage background, Paper paper, int width, int height) {
        paint(graphics, ink, background, paper, width, height, 1);
    }

    public static void paint(Graphics2D graphics, BufferedImage ink, BufferedImage background, Paper paper, int width, int height, int density) {
        paintBackground(graphics, background, paper, width, height, density);
        graphics.drawImage(ink, 0, 0, width, height, null);
    }

    public static void paintBackground(Graphics2D graphics, BufferedImage background, Paper paper, int width, int height, int density) {
        if (density > 1) {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        }
        if (background == null) {
            paintPaper(graphics, paper, width, height, density);
        } else {
            graphics.drawImage(background, 0, 0, width, height, null);
        }
    }

    public static BufferedImage fitImage(BufferedImage source, int width, int height) {
        return renderImage(source, width, height, ImagePlacement.FIT);
    }

    public static BufferedImage renderImage(BufferedImage source, int width, int height, ImagePlacement placement) {
        if (source.getWidth() == width && source.getHeight() == height && !source.getColorModel().hasAlpha()
                && placement.equals(ImagePlacement.FIT)) {
            return source;
        }
        BufferedImage paper = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = paper.createGraphics();
        try {
            paintImage(graphics, source, width, height, placement);
        } finally {
            graphics.dispose();
        }
        return paper;
    }

    public static void paintImage(Graphics2D graphics, BufferedImage source, int width, int height, ImagePlacement placement) {
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, width, height);
        double fit = Math.min((double) width / source.getWidth(), (double) height / source.getHeight());
        double scale = fit * placement.getScale() / 100;
        double fittedWidth = Math.max(1, Math.round(source.getWidth() * scale));
        double fittedHeight = Math.max(1, Math.round(source.getHeight() * scale));
        java.awt.geom.AffineTransform transform = new java.awt.geom.AffineTransform();
        transform.translate(Math.floor((width - fittedWidth) / 2) + placement.getX(),
                Math.floor((height - fittedHeight) / 2) + placement.getY());
        transform.scale(fittedWidth / source.getWidth(), fittedHeight / source.getHeight());
        Graphics2D image = (Graphics2D) graphics.create();
        try {
            image.setComposite(AlphaComposite.SrcOver.derive(placement.getOpacity() / 100f));
            image.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            image.drawImage(source, transform, null);
        } finally {
            image.dispose();
        }
    }

    public static BufferedImage render(Paper paper, int width, int height) {
        return render(paper, width, height, 1);
    }

    public static BufferedImage render(Paper paper, int width, int height, int density) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            paintPaper(graphics, paper, width, height, density);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private static void paintPaper(Graphics2D graphics, Paper paper, int width, int height, int density) {
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, width, height);
        graphics.setColor(GUIDE);
        int spacing = SPACING * density;
        Rectangle clip = graphics.getClipBounds();
        int left = clip == null ? 0 : Math.max(0, clip.x / spacing * spacing);
        int top = clip == null ? 0 : Math.max(0, clip.y / spacing * spacing);
        int right = clip == null ? width : Math.min(width, clip.x + clip.width);
        int bottom = clip == null ? height : Math.min(height, clip.y + clip.height);
        if (paper == Paper.GRID || paper == Paper.RULED) {
            for (int y = top; y < bottom; y += spacing) {
                graphics.fillRect(left, y, right - left, density);
            }
        }
        if (paper == Paper.GRID) {
            for (int x = left; x < right; x += spacing) {
                graphics.fillRect(x, top, density, bottom - top);
            }
        }
        if (paper == Paper.DOTS) {
            for (int y = top; y < bottom; y += spacing) {
                for (int x = left; x < right; x += spacing) {
                    graphics.fillRect(x, y, 2 * density, 2 * density);
                }
            }
        }
    }
}
