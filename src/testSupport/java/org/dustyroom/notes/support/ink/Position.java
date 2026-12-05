package org.dustyroom.notes.support.ink;

import java.awt.Point;
import lombok.Value;

@Value
class Position {
    int x;
    int y;

    Point toPoint() {
        return new Point(x, y);
    }
}
