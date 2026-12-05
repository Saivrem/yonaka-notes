package org.dustyroom.notes.support.ink;

import java.awt.Point;
import lombok.Value;
import org.dustyroom.notes.be.models.Notebook;

@Value
class Dot {
    int x;
    int y;
    int width;

    void draw(Notebook notebook) {
        Point point = new Point(x, y);
        notebook.draw(point, point, width);
    }
}
