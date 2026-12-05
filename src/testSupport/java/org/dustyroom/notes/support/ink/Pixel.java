package org.dustyroom.notes.support.ink;

import java.awt.image.BufferedImage;
import java.util.HexFormat;
import lombok.Value;

@Value
class Pixel {
    int x;
    int y;
    String argb;

    Pixel read(BufferedImage page) {
        return new Pixel(x, y, HexFormat.of().toHexDigits(page.getRGB(x, y)));
    }
}
