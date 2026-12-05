package org.dustyroom.notes.support.editor;

import java.awt.Point;
import lombok.Value;

@Value
public class PointerSample {
    String event;
    int x;
    int y;
    double pressure;

    public Point point() {
        return new Point(x, y);
    }
}
