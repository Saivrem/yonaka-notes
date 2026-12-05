package org.dustyroom.notes.support.pen;

import java.awt.Point;
import java.awt.image.BufferedImage;
import org.dustyroom.notes.be.services.InkPen;
import org.dustyroom.notes.be.utils.RasterImages;

import static org.junit.jupiter.api.Assertions.assertEquals;

public final class StrokeAxes {
    private final PenLine line;
    private final BufferedImage horizontal;
    private final BufferedImage vertical;
    private final double first;
    private final double last;

    public StrokeAxes(PenLine line, int size, double from, double to) {
        this.line = line;
        horizontal = line.blank();
        vertical = RasterImages.blank(line.getHeight(), line.getWidth());
        first = InkPen.diameter(size, from);
        last = InkPen.diameter(size, to);
    }

    public void draw() {
        int y = line.getY();
        InkPen.draw(horizontal, new Point(line.getEnd(), y), new Point(line.getStart(), y), first, last);
        InkPen.draw(vertical, new Point(y, line.getEnd()), new Point(y, line.getStart()), first, last);
    }

    public void erase() {
        int y = line.getY() + 2;
        InkPen.erase(horizontal, new Point(line.getStart(), y), new Point(line.getEnd(), y), last, first);
        InkPen.erase(vertical, new Point(y, line.getStart()), new Point(y, line.getEnd()), last, first);
    }

    public void assertTransposed() {
        for (int x = 0; x < horizontal.getWidth(); x++) {
            for (int y = 0; y < horizontal.getHeight(); y++) {
                assertEquals(horizontal.getRGB(x, y), vertical.getRGB(y, x));
            }
        }
    }
}
