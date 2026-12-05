package org.dustyroom.notes.be.models;

import lombok.Value;
import org.dustyroom.notes.be.i18n.I18n;

@Value
public class SheetSize {
    int width;
    int height;
    int dpi;

    public SheetSize(int width, int height, int dpi) {
        if (width <= 0 || height <= 0 || dpi <= 0) {
            throw new IllegalArgumentException(I18n.text("size.positive"));
        }
        // Saving needs ink, paper and composite rasters in memory together.
        if ((long) width * height > 36_000_000) {
            throw new IllegalArgumentException(I18n.text("size.limit"));
        }
        this.width = width;
        this.height = height;
        this.dpi = dpi;
    }

    public static SheetSize millimetres(double width, double height, int dpi) {
        return new SheetSize(pixels(width, dpi), pixels(height, dpi), dpi);
    }

    private static int pixels(double mm, int dpi) {
        long value = Math.round(mm / 25.4 * dpi);
        if (value < 1 || value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(I18n.text("size.minimum"));
        }
        return (int) value;
    }
}
