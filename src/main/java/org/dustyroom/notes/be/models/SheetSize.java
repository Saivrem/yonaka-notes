package org.dustyroom.notes.be.models;

public record SheetSize(int width, int height, int dpi) {
    public SheetSize {
        if (width <= 0 || height <= 0 || dpi <= 0) {
            throw new IllegalArgumentException("Размеры и DPI должны быть положительными.");
        }
        // Saving needs ink, paper and composite rasters in memory together.
        if ((long) width * height > 36_000_000) {
            throw new IllegalArgumentException("Размер листа превышает 36 мегапикселей.");
        }
    }

    public static SheetSize millimetres(double width, double height, int dpi) {
        return new SheetSize(pixels(width, dpi), pixels(height, dpi), dpi);
    }

    private static int pixels(double mm, int dpi) {
        long value = Math.round(mm / 25.4 * dpi);
        if (value < 1 || value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Введите размер, соответствующий хотя бы одному пикселю.");
        }
        return (int) value;
    }
}
