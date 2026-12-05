package org.dustyroom.notes.support.page;

import java.awt.image.BufferedImage;
import lombok.Value;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Value
class RasterProbe {
    int x;
    int y;
    Integer argb;
    Integer band;
    Integer value;

    void assertMatches(BufferedImage image, String name) {
        if (band == null) {
            assertEquals(argb.intValue(), image.getRGB(x, y), name);
        } else {
            assertEquals(value.intValue(), image.getRaster().getSample(x, y, band), name);
        }
    }

    void paint(BufferedImage image) {
        image.setRGB(x, y, argb);
    }
}
