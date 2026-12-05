package org.dustyroom.notes.support.page;

import java.awt.Rectangle;
import lombok.Value;
import org.dustyroom.notes.be.models.Notebook;

@Value
class InkMoveCase {
    int x;
    int y;
    int width;
    int height;
    int dx;
    int dy;

    void apply(Notebook book) {
        book.moveInk(new Rectangle(x, y, width, height), dx, dy);
    }
}
