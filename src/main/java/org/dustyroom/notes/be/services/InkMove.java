package org.dustyroom.notes.be.services;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.awt.image.WritableRaster;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** Reads every source sample from the original page, even where the two rectangles overlap. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class InkMove {
    public static BufferedImage render(BufferedImage page, Rectangle area, Rectangle source,
                                       Rectangle destination, int dx, int dy) {
        WritableRaster raster = page.getColorModel().createCompatibleWritableRaster(area.width, area.height);
        raster.setRect(page.getRaster().createChild(area.x, area.y, area.width, area.height, 0, 0, null));
        BufferedImage result = new BufferedImage(page.getColorModel(), raster, page.isAlphaPremultiplied(), null);
        ColorModel colors = page.getColorModel();
        Object clear = colors.getDataElements(0, null);
        Object ink = null;
        Object base = null;
        float[] foreground = null;
        float[] background = null;
        int alpha = colors.getNumColorComponents();
        for (int row = 0; row < area.height; row++) {
            for (int col = 0; col < area.width; col++) {
                int px = area.x + col;
                int py = area.y + row;
                if (source.contains(px, py)) {
                    raster.setDataElements(col, row, clear);
                }
                if (!destination.contains(px, py)) {
                    continue;
                }
                ink = page.getRaster().getDataElements(px - dx, py - dy, ink);
                foreground = colors.getNormalizedComponents(ink, foreground, 0);
                float opacity = foreground[alpha];
                if (opacity == 0) {
                    continue;
                }
                base = raster.getDataElements(col, row, base);
                background = colors.getNormalizedComponents(base, background, 0);
                if (opacity == 1 || background[alpha] == 0) {
                    raster.setDataElements(col, row, ink);
                } else {
                    float remaining = background[alpha] * (1 - opacity);
                    float combined = opacity + remaining;
                    for (int band = 0; band < alpha; band++) {
                        background[band] = (foreground[band] * opacity + background[band] * remaining) / combined;
                    }
                    background[alpha] = combined;
                    base = colors.getDataElements(background, 0, base);
                    raster.setDataElements(col, row, base);
                }
            }
        }
        return result;
    }
}
