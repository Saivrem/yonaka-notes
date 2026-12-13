package org.dustyroom.notes.be.utils;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ColorConvertOp;
import java.awt.image.ComponentColorModel;
import java.awt.image.ComponentSampleModel;
import java.awt.image.DataBuffer;
import java.awt.image.Raster;
import java.awt.image.WritableRaster;
import java.util.Arrays;
import java.util.stream.IntStream;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RasterImages {
    public static long pixelBytes(BufferedImage image) {
        DataBuffer data = image.getRaster().getDataBuffer();
        return (long) data.getSize() * data.getNumBanks() * DataBuffer.getDataTypeSize(data.getDataType()) / 8;
    }

    public static BufferedImage copy(BufferedImage source) {
        return new BufferedImage(source.getColorModel(), source.copyData(null), source.isAlphaPremultiplied(), null);
    }

    public static boolean isOpaqueRgb8(BufferedImage source) {
        return source.getColorModel() instanceof ComponentColorModel colors
                && !colors.hasAlpha() && colors.getColorSpace().isCS_sRGB()
                && colors.getTransferType() == DataBuffer.TYPE_BYTE && colors.getPixelSize() == 24;
    }

    private static boolean isStraightRgba8(BufferedImage source) {
        return source.getColorModel() instanceof ComponentColorModel colors
                && colors.getTransparency() == Transparency.TRANSLUCENT && !colors.isAlphaPremultiplied()
                && colors.getColorSpace().isCS_sRGB() && colors.getTransferType() == DataBuffer.TYPE_BYTE
                && Arrays.equals(colors.getComponentSize(), new int[]{8, 8, 8, 8})
                && source.getSampleModel() instanceof ComponentSampleModel;
    }

    public static BufferedImage displayCopy(BufferedImage source) {
        int type = source.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB_PRE : BufferedImage.TYPE_INT_RGB;
        BufferedImage display = new BufferedImage(source.getWidth(), source.getHeight(), type);
        if (source.getType() == BufferedImage.TYPE_CUSTOM) {
            if (isOpaqueRgb8(source)) {
                if (source.getSampleModel() instanceof ComponentSampleModel
                        && Arrays.equals(source.getColorModel().getComponentSize(), new int[]{8, 8, 8})) {
                    copyRgb(source.getRaster(), display.getRaster());
                } else {
                    display.getRaster().setRect(source.getRaster());
                }
                return display;
            }
            if (isStraightRgba8(source)) {
                copyPremultiplied(source.getRaster(), display.getRaster());
                return display;
            }
        }

        drawDisplay(source, display, 0, 0);
        return display;
    }

    public static void updateDisplay(BufferedImage source, BufferedImage display, Rectangle region) {
        Rectangle area = region.intersection(source.getRaster().getBounds());
        if (!area.isEmpty()) {
            drawDisplay(source.getSubimage(area.x, area.y, area.width, area.height), display, area.x, area.y);
        }
    }

    private static void drawDisplay(BufferedImage source, BufferedImage display, int x, int y) {
        Graphics2D graphics = display.createGraphics();
        try {
            graphics.setComposite(AlphaComposite.Src);
            graphics.drawImage(source, x, y, null);
        } finally {
            graphics.dispose();
        }
    }

    private static void copyRgb(Raster source, WritableRaster display) {
        int width = source.getWidth();
        byte[] rgb = new byte[width * 3];
        int[] pixels = new int[width];
        for (int y = 0; y < source.getHeight(); y++) {
            source.getDataElements(0, y, width, 1, rgb);
            for (int x = 0, offset = 0; x < width; x++, offset += 3) {
                int red = rgb[offset] & 255;
                int green = rgb[offset + 1] & 255;
                int blue = rgb[offset + 2] & 255;
                pixels[x] = red << 16 | green << 8 | blue;
            }
            display.setDataElements(0, y, width, 1, pixels);
        }
    }

    private static void copyPremultiplied(Raster source, WritableRaster display) {
        int width = source.getWidth();
        byte[] rgba = new byte[width * 4];
        int[] argb = new int[width];
        for (int y = 0; y < source.getHeight(); y++) {
            // Read in component order, including for subimages with an offset or a larger stride.
            source.getDataElements(0, y, width, 1, rgba);
            for (int x = 0, offset = 0; x < width; x++, offset += 4) {
                int alpha = rgba[offset + 3] & 255;
                if (alpha == 0) {
                    argb[x] = 0;
                    continue;
                }

                int red = rgba[offset] & 255;
                int green = rgba[offset + 1] & 255;
                int blue = rgba[offset + 2] & 255;
                if (alpha != 255) {
                    // Round to the nearest byte, as Java2D does for AlphaComposite.Src.
                    red = (red * alpha + 127) / 255;
                    green = (green * alpha + 127) / 255;
                    blue = (blue * alpha + 127) / 255;
                }
                argb[x] = alpha << 24 | red << 16 | green << 8 | blue;
            }
            display.setDataElements(0, y, width, 1, argb);
        }
    }

    public static BufferedImage blank(int width, int height) {
        return new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
    }

    public static BufferedImage withAlpha(BufferedImage original) {
        if (original.getColorModel() instanceof ComponentColorModel colors && !colors.hasAlpha()
                && (colors.getTransferType() == DataBuffer.TYPE_USHORT || isGray(original))) {
            // Preserve 16-bit source samples outside the erased region.
            int bands = colors.getNumColorComponents();
            int[] bits = Arrays.copyOf(colors.getComponentSize(), bands + 1);
            bits[bands] = colors.getComponentSize(0);
            ComponentColorModel rgba = new ComponentColorModel(colors.getColorSpace(), bits, true, false,
                    Transparency.TRANSLUCENT, colors.getTransferType());
            int width = original.getWidth();
            int height = original.getHeight();
            WritableRaster raster = rgba.createCompatibleWritableRaster(width, height);
            raster.createWritableChild(0, 0, width, height, 0, 0, IntStream.range(0, bands).toArray())
                    .setRect(original.getRaster());
            fillAlpha(raster, rgba);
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

    public static boolean isGray(BufferedImage image) {
        return image.getColorModel().getColorSpace().getType() == ColorSpace.TYPE_GRAY;
    }

    /** Standard gray samples and linear RGB use the same transfer curve. */
    public static BufferedImage colorizeGray(BufferedImage gray) {
        int type = gray.getRaster().getTransferType();
        int rgbType = type == DataBuffer.TYPE_BYTE ? DataBuffer.TYPE_USHORT : type;
        ComponentColorModel colors = new ComponentColorModel(ColorSpace.getInstance(ColorSpace.CS_LINEAR_RGB),
                true, gray.isAlphaPremultiplied(), Transparency.TRANSLUCENT, rgbType);
        int width = gray.getWidth();
        int height = gray.getHeight();
        WritableRaster raster = colors.createCompatibleWritableRaster(width, height);
        BufferedImage rgb = new BufferedImage(colors, raster, gray.isAlphaPremultiplied(), null);
        if (gray.getColorModel().getColorSpace() != ColorSpace.getInstance(ColorSpace.CS_GRAY)
                || gray.getColorModel().getComponentSize(0) != DataBuffer.getDataTypeSize(type)) {
            new ColorConvertOp(null).filter(gray, rgb);
            return rgb;
        }
        int channels = gray.getRaster().getNumBands();
        for (int band = 0; band < channels; band++) {
            double[] row = new double[width];
            for (int y = 0; y < height; y++) {
                gray.getRaster().getSamples(0, y, width, 1, band, row);
                if (rgbType != type) {
                    for (int x = 0; x < width; x++) {
                        row[x] *= 257; // Expand 8-bit samples exactly into 16 bits.
                    }
                }
                if (band == 0) {
                    for (int channel = 0; channel < 3; channel++) {
                        raster.setSamples(0, y, width, 1, channel, row);
                    }
                } else {
                    raster.setSamples(0, y, width, 1, 3, row);
                }
            }
        }
        if (!gray.getColorModel().hasAlpha()) {
            fillAlpha(raster, colors);
        }
        return rgb;
    }

    private static void fillAlpha(WritableRaster raster, ComponentColorModel colors) {
        int alpha = colors.getNumColorComponents();
        WritableRaster sample = colors.createCompatibleWritableRaster(1, 1);
        sample.setDataElements(0, 0, colors.getDataElements(Color.WHITE.getRGB(), null));
        double[] row = new double[raster.getWidth()];
        Arrays.fill(row, sample.getSampleDouble(0, 0, alpha));
        for (int y = 0; y < raster.getHeight(); y++) {
            raster.setSamples(0, y, row.length, 1, alpha, row);
        }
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
