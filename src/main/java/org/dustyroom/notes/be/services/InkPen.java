package org.dustyroom.notes.be.services;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;

public final class InkPen {
    public static final int MAX_WIDTH = 64;

    private InkPen() {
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
        stroke(page, start, end, startWidth, width, AlphaComposite.SrcOver);
    }

    public static void erase(BufferedImage page, Point start, Point end, double startWidth, double endWidth) {
        stroke(page, start, end, startWidth, endWidth, AlphaComposite.Clear);
    }

    private static void stroke(BufferedImage page, Point start, Point end, double startWidth, double width,
                               AlphaComposite composite) {
        if (!(startWidth >= 1 && startWidth <= MAX_WIDTH && width >= 1 && width <= MAX_WIDTH)) {
            throw new IllegalArgumentException("Pen width must be between 1 and " + MAX_WIDTH);
        }

        Graphics2D ink = page.createGraphics();
        try {
            ink.setComposite(composite);
            ink.setColor(Color.BLACK);
            paintSegment(ink, page, start, end, startWidth, width);
        } finally {
            ink.dispose();
        }
    }

    private static void paintSegment(Graphics2D ink, BufferedImage page, Point start, Point end,
                                     double startWidth, double endWidth) {
        double startOffset = centerOffset(startWidth);
        double endOffset = centerOffset(endWidth);
        double offsetChange = endOffset - startOffset;
        boolean vertical = Math.abs((double) end.y - start.y + offsetChange)
                > Math.abs((double) end.x - start.x + offsetChange);
        double u0 = (vertical ? start.y : start.x) + startOffset;
        double v0 = (vertical ? start.x : start.y) + startOffset;
        double u1 = (vertical ? end.y : end.x) + endOffset;
        double v1 = (vertical ? end.x : end.y) + endOffset;
        double du = u1 - u0;
        double dv = v1 - v0;
        double radius = startWidth / 2;
        double dr = (endWidth - startWidth) / 2;
        double largest = Math.max(startWidth, endWidth) / 2;
        int uLimit = vertical ? page.getHeight() : page.getWidth();
        int vLimit = vertical ? page.getWidth() : page.getHeight();
        int first = Math.max(0, (int) Math.ceil(Math.min(u0, u1) - largest));
        int last = Math.min(uLimit - 1, (int) Math.floor(Math.max(u0, u1) + largest));

        // The stroke is the union of disks between the samples. Scan its long axis
        // so a transposed stroke evaluates exactly the same pixel-center distances.
        double curvature = du * du + dv * dv - dr * dr;
        // Along the major axis the centerline slope is at most one. A disk reaching
        // a slice may move one radius sideways and cover another radius from there.
        double reach = 2 * largest;
        for (int u = first; u <= last; u++) {
            double along = du == 0 ? 0 : Math.clamp((u - u0) / du, 0, 1);
            double center = v0 + along * dv;
            int low = Math.max(0, (int) Math.ceil(center - reach - 1));
            int high = Math.min(vLimit - 1, (int) Math.floor(center + reach + 1));
            int begin = low;
            while (begin <= high && !covered(u - u0, begin - v0, du, dv, radius, dr, curvature)) {
                begin++;
            }
            while (high >= begin && !covered(u - u0, high - v0, du, dv, radius, dr, curvature)) {
                high--;
            }
            if (high >= begin) {
                int length = high - begin + 1;
                if (vertical) {
                    ink.fillRect(begin, u, length, 1);
                } else {
                    ink.fillRect(u, begin, 1, length);
                }
            }
        }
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

    private static double centerOffset(double width) {
        // Pixel centers use integer coordinates here. Center even diameters between pixels.
        return width == Math.rint(width) && (int) width % 2 == 0 ? -0.5 : 0;
    }
}
