package org.dustyroom.notes.support.ink;

import java.awt.image.BufferedImage;
import lombok.Value;

@Value
class Sample {
    int x;
    int y;
    int band;
    int value;

    Sample read(BufferedImage page) {
        return new Sample(x, y, band, page.getRaster().getSample(x, y, band));
    }
}
