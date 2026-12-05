package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.image.BufferedImage;
import java.awt.image.WritableRaster;
import java.util.function.Consumer;
import javax.swing.UIManager;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** Applies the current paper appearance to a screen copy of the composited document. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class SheetDisplay {
    static void paint(Graphics2D target, int width, int height, Consumer<Graphics2D> paintDocument) {
        Color paper = UIManager.getColor("Notes.darkPaper");
        if (paper == null) {
            paintDocument.accept(target);
            return;
        }
        Rectangle visible = damage(target, width, height);
        if (!visible.isEmpty()) {
            paintDark(target, visible, target.getTransform().createTransformedShape(visible).getBounds(), paper, paintDocument);
        }
    }

    static Rectangle damage(Graphics2D target, int width, int height) {
        Rectangle bounds = new Rectangle(width, height);
        Rectangle clip = target.getClipBounds();
        return clip == null ? bounds : bounds.intersection(clip);
    }

    static BufferedImage paintDark(Graphics2D target, Rectangle visible, Rectangle pixels, Color paper,
                                   Consumer<Graphics2D> paintDocument) {
        // Render only damaged screen pixels, at the display's native (including Retina) resolution.
        AffineTransform transform = target.getTransform();
        if (pixels.isEmpty()) {
            return null;
        }
        BufferedImage image = new BufferedImage(pixels.width, pixels.height, BufferedImage.TYPE_INT_RGB);
        Graphics2D buffer = image.createGraphics();
        try {
            buffer.setRenderingHints(target.getRenderingHints());
            buffer.translate(-pixels.x, -pixels.y);
            buffer.transform(transform);
            buffer.clip(visible);
            paintDocument.accept(buffer);
        } finally {
            buffer.dispose();
        }
        tint(image, paper);

        try {
            AffineTransform placement = transform.createInverse();
            placement.translate(pixels.x, pixels.y);
            target.drawImage(image, placement, null);
        } catch (NoninvertibleTransformException ignored) {
            // A collapsed transform has no visible sheet area.
        }
        return image;
    }

    static void tint(BufferedImage image, Color paper) {
        // Keep the raster trackable so Java2D can cache the finished image on the display device.
        WritableRaster raster = image.getRaster();
        int[] row = new int[image.getWidth()];
        int red = paper.getRed();
        int green = paper.getGreen();
        int blue = paper.getBlue();
        int paperRgb = paper.getRGB() & 0xffffff;
        for (int y = 0; y < image.getHeight(); y++) {
            raster.getDataElements(0, y, row.length, 1, row);
            for (int x = 0; x < row.length; x++) {
                int rgb = row[x];
                if ((rgb & 0xffffff) == 0xffffff) {
                    row[x] = paperRgb;
                    continue;
                }
                int r = rgb >> 16 & 255;
                int g = rgb >> 8 & 255;
                int b = rgb & 255;
                // Decompose into white, black and chromatic contributions. Recolor only the neutrals.
                int white = Math.min(r, Math.min(g, b));
                int black = 255 - Math.max(r, Math.max(g, b));
                int offset = black - white;
                r += offset + (white * red + 127) / 255;
                g += offset + (white * green + 127) / 255;
                b += offset + (white * blue + 127) / 255;
                row[x] = r << 16 | g << 8 | b;
            }
            raster.setDataElements(0, y, row.length, 1, row);
        }
    }
}
