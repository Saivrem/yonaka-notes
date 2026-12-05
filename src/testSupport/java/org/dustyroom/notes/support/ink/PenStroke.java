package org.dustyroom.notes.support.ink;

import java.awt.Color;
import java.awt.Point;
import java.util.List;
import lombok.Value;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.InkPen;

@Value
class PenStroke {
    String argb;
    int width;
    List<Position> points;

    void stroke(Notebook notebook) {
        if (argb == null || argb.length() != 8 || points == null || points.size() < 2 || width <= 0) {
            throw new IllegalArgumentException("A stroke requires eight ARGB digits, positive width and at least two points");
        }

        InkPen pen = new InkPen(new Color(Integer.parseUnsignedInt(argb, 16), true));
        Point start = points.getFirst().toPoint();
        for (Position position : points.subList(1, points.size())) {
            Point end = position.toPoint();
            notebook.stroke(pen, start, end, width, width);
            start = end;
        }
    }
}
