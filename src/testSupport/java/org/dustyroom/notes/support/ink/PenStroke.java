package org.dustyroom.notes.support.ink;

import java.awt.Color;
import java.awt.Point;
import java.util.List;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.InkPen;

record PenStroke(String argb, int width, List<Position> points) {
    PenStroke {
        if (argb == null || argb.length() != 8 || points == null || points.size() < 2 || width <= 0) {
            throw new IllegalArgumentException("A stroke requires eight ARGB digits, positive width and at least two points");
        }
    }

    private record Position(int x, int y) {
        Point point() {
            return new Point(x, y);
        }
    }

    void stroke(Notebook notebook) {
        InkPen pen = new InkPen(new Color(Integer.parseUnsignedInt(argb, 16), true));
        Point start = points.getFirst().point();
        for (Position position : points.subList(1, points.size())) {
            Point end = position.point();
            notebook.stroke(pen, start, end, width, width);
            start = end;
        }
    }
}
