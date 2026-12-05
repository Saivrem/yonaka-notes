package org.dustyroom.notes.be.models;

import java.awt.image.BufferedImage;
import lombok.Value;

@Value
class InkPatch {
    int x;
    int y;
    BufferedImage image;
}
