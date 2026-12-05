package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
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
        Rectangle visible = new Rectangle(width, height);
        Rectangle clip = target.getClipBounds();
        if (clip != null) {
            visible = visible.intersection(clip);
        }
        if (visible.isEmpty()) {
            return;
        }
        // Render only damaged screen pixels, at the display's native (including Retina) resolution.
        AffineTransform transform = target.getTransform();
        Rectangle pixels = transform.createTransformedShape(visible).getBounds();
        if (pixels.isEmpty()) {
            return;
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
    }

    static void tint(BufferedImage image, Color paper) {
        int[] pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        int red = paper.getRed();
        int green = paper.getGreen();
        int blue = paper.getBlue();
        for (int i = 0; i < pixels.length; i++) {
            int rgb = pixels[i];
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
            pixels[i] = r << 16 | g << 8 | b;
        }
    }
}
