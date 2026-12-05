package org.dustyroom.notes.support.pen;

import java.awt.Color;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import lombok.Value;
import org.dustyroom.notes.be.models.DrawingTool;
import org.dustyroom.notes.be.services.InkPen;
import org.dustyroom.notes.be.utils.RasterImages;

import static org.junit.jupiter.api.Assertions.*;

@Value
public class PenLine {
    int width;
    int height;
    int start;
    int end;
    int y;

    public BufferedImage blank() {
        return RasterImages.blank(width, height);
    }

    public BufferedImage strokeAndTap(int size) {
        BufferedImage page = RasterImages.filled(width, height, Color.WHITE);
        Point tap = new Point(start, y);
        InkPen.draw(page, tap, tap, size);
        InkPen.draw(page, new Point(128, y), new Point(end, y), size);
        return page;
    }

    public void assertDiameter(BufferedImage page, int size) {
        assertEquals(size, inkHeight(page, start), 0.25, "tap");
        assertEquals(size, inkHeight(page, 164), 0.01, "drag");
    }

    public BufferedImage taper() {
        BufferedImage page = RasterImages.filled(width, height, Color.WHITE);
        Point peak = new Point((start + end) / 2, y);
        InkPen.draw(page, new Point(start, y), peak, 1, 17);
        InkPen.draw(page, peak, new Point(end, y), 17, 1);
        return page;
    }

    public void assertContinuousTaper(BufferedImage page) {
        assertEquals(1, inkHeight(page, start), 0.2);
        assertEquals(17, inkHeight(page, 55), 0.2);
        assertEquals(1, inkHeight(page, end), 0.2);
        assertEquals(9, inkHeight(page, 30), 1);
        assertEquals(9, inkHeight(page, 80), 1);
        for (int x = start + 1; x < end; x++) {
            assertEquals(Color.BLACK.getRGB(), page.getRGB(x, y), "x=" + x);
        }
    }

    private static double inkHeight(BufferedImage page, int x) {
        double coverage = 0;
        for (int row = 0; row < page.getHeight(); row++) {
            coverage += 1 - (page.getRGB(x, row) & 255) / 255.0;
        }
        return coverage;
    }

    public void pencilStroke(InkPen pencil, BufferedImage image, double from, double to, double size, int step) {
        pencil.setSegmentPressure(from, to);
        for (int x = start; x < end; x += step) {
            pencil.stroke(image, new Point(x, y), new Point(Math.min(x + step, end), y), size, size);
        }
    }

    public void press(InkPen pencil, BufferedImage image, double size) {
        Point point = new Point(start, y);
        pencil.stroke(image, point, point, size, size);
    }

    public int opacity(BufferedImage image) {
        return image.getRGB(start, y) >>> 24;
    }

    public void assertIncreasingTone(BufferedImage image) {
        int light = opacity(image);
        int medium = image.getRGB((start + end) / 2, y) >>> 24;
        int firm = image.getRGB(end, y) >>> 24;
        assertTrue(light > 0 && light < medium && medium < firm);
    }

    public InkPen pencil() {
        return new InkPen(DrawingTool.PENCIL, Color.BLACK);
    }

    public int[] grain(BufferedImage image) {
        return image.getRGB(10, y, 75, 1, null, 0, 75);
    }

    public void assertReinforced(int[] before, BufferedImage image) {
        int[] after = grain(image);
        for (int i = 0; i < before.length; i++) {
            assertTrue((after[i] >>> 24) > (before[i] >>> 24), "grain sample " + i);
        }
    }

    public void assertVariedGrain(int[] samples) {
        assertTrue(Arrays.stream(samples).distinct().count() > 10);
    }

    public void diagonal(BufferedImage image, boolean erase, int step) {
        if (erase) {
            int[] black = new int[width * height];
            Arrays.fill(black, Color.BLACK.getRGB());
            image.setRGB(0, 0, width, height, black, 0, width);
        }
        InkPen pen = new InkPen(erase);
        Point previous = new Point(start, start);
        pen.stroke(image, previous, previous, 1.5, 1.5);
        for (int x = start + step; x <= end; x += step) {
            Point next = new Point(x, x);
            pen.stroke(image, previous, next, 1.5, 1.5);
            previous = next;
        }
        pen.stroke(image, previous, previous, 1.5, 1.5);
    }

    public void assertDiagonal(BufferedImage sparse, BufferedImage dense, boolean erase) {
        double area = 0;
        for (int x = 0; x < width; x++) {
            for (int row = 0; row < height; row++) {
                int alpha = sparse.getRGB(x, row) >>> 24;
                assertEquals(alpha, dense.getRGB(x, row) >>> 24);
                if (x >= 12 && x < 68) {
                    area += (erase ? 255 - alpha : alpha) / 255.0;
                }
            }
        }
        assertEquals(1.5, area / (56 * Math.sqrt(2)), 0.06);
    }
}
