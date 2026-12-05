package org.dustyroom.notes.support.ink;

import java.awt.image.BufferedImage;
import java.util.List;
import lombok.Value;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@Value
public class InkPixels {
    List<Pixel> colors;
    List<Sample> samples;

    public void assertMatches(BufferedImage page, String state) {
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
