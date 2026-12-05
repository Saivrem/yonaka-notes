package org.dustyroom.notes.support.page;

import java.awt.Point;
import lombok.Value;
import org.dustyroom.notes.be.models.Notebook;

@Value
class StrokeLine {
    int x;
    int y;
    int endX;
    int endY;
    int width;

    void draw(Notebook notebook) {
        notebook.draw(new Point(x, y), new Point(endX, endY), width);
    }

    void erase(Notebook notebook) {
        notebook.erase(new Point(x, y), new Point(endX, endY), width);
    }
}
