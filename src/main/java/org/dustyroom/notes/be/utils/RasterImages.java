package org.dustyroom.notes.be.utils;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Transparency;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.WritableRaster;
import java.util.Arrays;
import java.util.stream.IntStream;

public final class RasterImages {
    private RasterImages() {
    }

    public static BufferedImage blank(int width, int height) {
        return new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    }

    public static BufferedImage withAlpha(BufferedImage original) {
        if (original.getColorModel() instanceof ComponentColorModel colors && !colors.hasAlpha()
                && colors.getTransferType() == DataBuffer.TYPE_USHORT) {
            // Preserve 16-bit source samples outside the erased region.
            int bands = colors.getNumColorComponents();
            int[] bits = Arrays.copyOf(colors.getComponentSize(), bands + 1);
            bits[bands] = 16;
            ComponentColorModel rgba = new ComponentColorModel(colors.getColorSpace(), bits, true, false,
                    Transparency.TRANSLUCENT, DataBuffer.TYPE_USHORT);
            int width = original.getWidth();
            int height = original.getHeight();
            WritableRaster raster = rgba.createCompatibleWritableRaster(width, height);
            raster.createWritableChild(0, 0, width, height, 0, 0, IntStream.range(0, bands).toArray())
                    .setRect(original.getRaster());
            int[] opaque = new int[width];
            Arrays.fill(opaque, 65535);
            for (int y = 0; y < height; y++) {
                raster.setSamples(0, y, width, 1, bands, opaque);
            }
            return new BufferedImage(rgba, raster, false, null);
        }
        BufferedImage image = blank(original.getWidth(), original.getHeight());
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.drawImage(original, 0, 0, null);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    public static BufferedImage filled(int width, int height, Color color) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(color);
            graphics.fillRect(0, 0, width, height);
        } finally {
            graphics.dispose();
        }
        return image;
    }
}
