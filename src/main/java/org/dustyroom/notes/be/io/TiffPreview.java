package org.dustyroom.notes.be.io;

import java.awt.image.BufferedImage;
import lombok.Value;

@Value
public class TiffPreview {
    BufferedImage image;
    int width;
    int height;
}
