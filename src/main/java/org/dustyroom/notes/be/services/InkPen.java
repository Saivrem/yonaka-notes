package org.dustyroom.notes.be.services;

import java.awt.AlphaComposite;
import java.awt.Color;
import org.dustyroom.notes.be.models.DrawingTool;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

public final class InkPen {
    public static final int MAX_WIDTH = 64;

    private static final double BRUSH_TIP = 0.5;
    private static final int GRID = 8;
    private static final double HALF_DIAGONAL = Math.sqrt(0.5);
    private final DrawingTool tool;
    private double startTone = 1;
    private double endTone = 1;
    private final Color color;
    private final Map<Long, Edge> edges = new HashMap<>();

    private record Edge(long mask, double tone, Object original) {
    }

    public InkPen(boolean erasing) {
        this(erasing ? DrawingTool.ERASER : DrawingTool.PEN, Color.BLACK);
    }

    public InkPen(Color color) {
        this(DrawingTool.PEN, color);
    }

    public InkPen(DrawingTool tool, Color color) {
        this.tool = java.util.Objects.requireNonNull(tool);
        int alpha = Math.min(color.getAlpha(), Math.round(tool.maximumOpacity * 255 / 100f));
        this.color = tool == DrawingTool.ERASER ? Color.BLACK : new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
    }

    public Color color() {
        return color;
    }

    public boolean isErasing() {
        return tool == DrawingTool.ERASER;
    }

    public double width(int size, double pressure) {
        return width(tool, size, pressure);
    }

    public static double width(DrawingTool tool, int size, double pressure) {
        return switch (tool) {
            case PENCIL -> Math.max(1, size / 2.0);
            case BRUSH -> brushWidth(size, pressure);
            case HIGHLIGHTER -> Math.min(MAX_WIDTH / 2, size * 4);
            case ERASER -> Math.min(MAX_WIDTH, 1.2 * diameter(size, pressure));
            case PEN -> diameter(size, pressure);
        };
    }

    private static double brushWidth(int size, double pressure) {
        if (!Double.isFinite(pressure)) {
            return Math.max(1, size / 4.0);
        }
        double load = Math.clamp(pressure, 0, 1);
        return BRUSH_TIP + (size - BRUSH_TIP) * load * load;
    }

    public void setSegmentPressure(double from, double to) {
        if (tool == DrawingTool.PENCIL) {
            startTone = pencilTone(from);
            endTone = pencilTone(to);
        }
    }

    private static double pencilTone(double pressure) {
        double pressureLevel = Double.isFinite(pressure) ? Math.clamp(pressure, 0, 1) : 0.5;
        return 0.15 + 0.85 * pressureLevel;
    }

    public static void draw(BufferedImage page, Point start, Point end, int width) {
        draw(page, start, end, width, width);
    }

    public static double diameter(int maximum, double pressure) {
        if (!Double.isFinite(pressure)) {
            return maximum;
        }
        return 1 + (maximum - 1) * Math.clamp(pressure, 0.0, 1.0);
    }

    public static void draw(BufferedImage page, Point start, Point end, double startWidth, double width) {
        new InkPen(false).stroke(page, start, end, startWidth, width);
    }

    public static void erase(BufferedImage page, Point start, Point end, double startWidth, double endWidth) {
        new InkPen(true).stroke(page, start, end, startWidth, endWidth);
    }

    public void stroke(BufferedImage page, Point start, Point end, double startWidth, double width) {
        stroke(page, start, end, startWidth, width, (x, y) -> {});
    }

    @FunctionalInterface
    public interface PixelCapture {
        void beforePaint(int x, int y);
    }

    public void stroke(BufferedImage page, Point start, Point end, double startWidth, double width, PixelCapture capture) {
        double minimum = tool == DrawingTool.BRUSH ? BRUSH_TIP : 1;
        if (!(startWidth >= minimum && startWidth <= MAX_WIDTH && width >= minimum && width <= MAX_WIDTH)) {
            throw new IllegalArgumentException("Stroke width must be between " + minimum + " and " + MAX_WIDTH);
        }

        Graphics2D ink = page.createGraphics();
        try {
            ink.setColor(color);
            paintSegment(ink, page, start, end, startWidth, width, capture);
        } finally {
            ink.dispose();
        }
    }

    private void paintSegment(Graphics2D ink, BufferedImage page, Point start, Point end,
                              double startWidth, double endWidth, PixelCapture capture) {
        boolean vertical = Math.abs((double) end.y - start.y) > Math.abs((double) end.x - start.x);
        double u0 = vertical ? start.y : start.x;
        double v0 = vertical ? start.x : start.y;
        double u1 = vertical ? end.y : end.x;
        double v1 = vertical ? end.x : end.y;
        double du = u1 - u0;
        double dv = v1 - v0;
        double radius = startWidth / 2;
        double dr = (endWidth - startWidth) / 2;
        double largest = Math.max(startWidth, endWidth) / 2;
        int uLimit = vertical ? page.getHeight() : page.getWidth();
        int vLimit = vertical ? page.getWidth() : page.getHeight();
        int first = Math.max(0, (int) Math.ceil(Math.min(u0, u1) - largest - 0.5));
        int last = Math.min(uLimit - 1, (int) Math.floor(Math.max(u0, u1) + largest + 0.5));

        // The stroke is the union of disks between the samples. Scan its long axis
        // so a transposed stroke evaluates exactly the same pixel-center distances.
        double curvature = du * du + dv * dv - dr * dr;
        // Along the major axis the centerline slope is at most one. A disk reaching
        // a slice may move one radius sideways and cover another radius from there.
        double reach = 2 * largest;
        for (int u = first; u <= last; u++) {
            double along = du == 0 ? 0 : Math.clamp((u - u0) / du, 0, 1);
            double center = v0 + along * dv;
            double tone = du == 0 ? Math.max(startTone, endTone) : startTone + along * (endTone - startTone);
            int low = Math.max(0, (int) Math.ceil(center - reach - 1));
            int high = Math.min(vLimit - 1, (int) Math.floor(center + reach + 1));
            for (int v = low; v <= high; v++) {
                long mask = coverageMask(u - u0, v - v0, vertical, du, dv, radius, dr, curvature);
                if (mask != 0) {
                    int x = vertical ? v : u;
                    int y = vertical ? u : v;
                    capture.beforePaint(x, y);
                    paintPixel(ink, page, x, y, mask, tone);
                }
            }
        }
    }

    private static long coverageMask(double u, double v, boolean vertical, double du, double dv,
                                     double radius, double dr, double curvature) {
        // Test the whole pixel first. Only boundary pixels need subpixel sampling.
        if (!covered(u, v, du, dv, radius + HALF_DIAGONAL, dr, curvature)) {
            return 0;
        }
        if (Math.min(radius, radius + dr) >= HALF_DIAGONAL
                && covered(u, v, du, dv, radius - HALF_DIAGONAL, dr, curvature)) {
            return -1L;
        }
        long mask = 0;
        for (int sy = 0; sy < GRID; sy++) {
            double y = (sy + 0.5) / GRID - 0.5;
            for (int sx = 0; sx < GRID; sx++) {
                double x = (sx + 0.5) / GRID - 0.5;
                double sampleU = u + (vertical ? y : x);
                double sampleV = v + (vertical ? x : y);
                if (covered(sampleU, sampleV, du, dv, radius, dr, curvature)) {
                    mask |= 1L << (sy * GRID + sx);
                }
            }
        }
        return mask;
    }

    private void paintPixel(Graphics2D ink, BufferedImage page, int x, int y, long mask, double tone) {
        long key = (long) y * page.getWidth() + x;
        Edge previous = edges.get(key);
        if (previous != null) {
            mask |= previous.mask();
            tone = Math.max(tone, previous.tone());
            if (mask == previous.mask() && tone == previous.tone()) {
                return;
            }
            page.getRaster().setDataElements(x, y, previous.original());
        }
        // Composite the union of samples against the pixel as it was at pen-down.
        if (mask == -1L && tone == 1 && (color.getAlpha() < 255 || tool == DrawingTool.PENCIL)) {
            // Later samples cannot darken a fully covered pixel beyond its maximum tone.
            edges.put(key, new Edge(mask, tone, null));
        } else if (mask == -1L && tone == 1) {
            edges.remove(key);
        } else {
            Object original = previous == null ? page.getRaster().getDataElements(x, y, null) : previous.original();
            edges.put(key, new Edge(mask, tone, original));
        }
        if (tool == DrawingTool.PENCIL) {
            tone *= graphiteCoverage(x, y, tone);
        }
        float coverage = (float) (tone * Long.bitCount(mask) / (GRID * GRID));
        ink.setComposite(AlphaComposite.getInstance(isErasing() ? AlphaComposite.DST_OUT : AlphaComposite.SRC_OVER, coverage));
        ink.fillRect(x, y, 1, 1);
    }

    private static double graphiteCoverage(int x, int y, double tone) {
        // Hash page coordinates so adjacent segments share the same paper grain.
        int hash = x * 0x1f1f1f1f + y * 0x6c8e9cf5;
        hash = (hash ^ (hash >>> 16)) * 0x85ebca6b;
        hash ^= hash >>> 13;
        double grain = (hash & 255) / 255.0;
        double floor = 0.12 + 0.28 * tone;
        return floor + (1 - floor) * grain;
    }

    private static boolean covered(double u, double v, double du, double dv, double radius, double dr,
                                   double curvature) {
        // Minimize squared distance to the disk center minus squared radius over [0, 1].
        // When one endpoint disk contains the other, only the larger disk matters.
        double t;
        if (curvature > 0) {
            t = Math.clamp((u * du + v * dv + radius * dr) / curvature, 0, 1);
        } else {
            t = dr > 0 ? 1 : 0;
        }
        double x = u - t * du;
        double y = v - t * dv;
        double r = radius + t * dr;
        return x * x + y * y <= r * r;
    }
}
