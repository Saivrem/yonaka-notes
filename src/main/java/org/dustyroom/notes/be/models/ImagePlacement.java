package org.dustyroom.notes.be.models;

import lombok.Value;

/** Offsets in sheet raster pixels, scale relative to the centered fit, and opacity in percent. */
@Value
public class ImagePlacement {
    int x;
    int y;
    int scale;
    int opacity;

    public static final ImagePlacement FIT = new ImagePlacement(0, 0, 100, 100);

    public ImagePlacement(int x, int y, int scale, int opacity) {
        if (scale < 1 || scale > 1600 || opacity < 0 || opacity > 100) {
            throw new IllegalArgumentException("Invalid image scale or opacity");
        }
        this.x = x;
        this.y = y;
        this.scale = scale;
        this.opacity = opacity;
    }
}
