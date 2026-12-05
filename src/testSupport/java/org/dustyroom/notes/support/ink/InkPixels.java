package org.dustyroom.notes.support.ink;

import java.awt.image.BufferedImage;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

record InkPixels(List<Pixel> colors, List<Sample> samples) {
    private record Pixel(int x, int y, String argb) {
        Pixel read(BufferedImage page) {
            return new Pixel(x, y, HexFormat.of().toHexDigits(page.getRGB(x, y)));
        }
    }

    private record Sample(int x, int y, int band, int value) {
        Sample read(BufferedImage page) {
            return new Sample(x, y, band, page.getRaster().getSample(x, y, band));
        }
    }

    void assertMatches(BufferedImage page, String state) {
        assertNotNull(page, state);
        List<Pixel> actualColors = colors.stream()
                                         .map(pixel -> pixel.read(page))
                                         .toList();
        List<Sample> actualSamples = samples.stream()
                                            .map(sample -> sample.read(page))
                                            .toList();
        assertEquals(this, new InkPixels(actualColors, actualSamples), state);
    }
}
