package org.dustyroom.notes.be.models;

/** Offsets in sheet raster pixels, scale relative to the centered fit, and opacity in percent. */
public record ImagePlacement(int x, int y, int scale, int opacity) {
    public static final ImagePlacement FIT = new ImagePlacement(0, 0, 100, 100);

    public ImagePlacement {
        if (scale < 1 || scale > 1600 || opacity < 0 || opacity > 100) {
            throw new IllegalArgumentException("Invalid image scale or opacity");
        }
    }
}
