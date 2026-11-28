package org.dustyroom.notes.be.services;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

public final class InkPen {
    public static final int DEFAULT_WIDTH = 1;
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

    public static void erase(BufferedImage page, Point start, Point end, int width) {
        stroke(page, start, end, width, width, AlphaComposite.Clear);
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
            ink.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            double offset = pixelCenter(width);
            if (startWidth != width) {
                drawTaper(ink, start, end, startWidth, width);
                return;
            }
            if (start.equals(end)) {
                double radius = width / 2.0;
                ink.fill(new Ellipse2D.Double(start.x + offset - radius, start.y + offset - radius, width, width));
            } else {
                ink.setStroke(new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                ink.draw(new Line2D.Double(start.x + offset, start.y + offset, end.x + offset, end.y + offset));
            }
        } finally {
            ink.dispose();
        }
    }

    private static double pixelCenter(double width) {
        return width == Math.rint(width) && (int) width % 2 == 0 ? 0.0 : 0.5;
    }

    private static void drawTaper(Graphics2D ink, Point start, Point end, double from, double to) {
        double x0 = start.x + pixelCenter(from);
        double y0 = start.y + pixelCenter(from);
        double x1 = end.x + pixelCenter(to);
        double y1 = end.y + pixelCenter(to);
        double r0 = from / 2;
        double r1 = to / 2;
        double length = Math.hypot(x1 - x0, y1 - y0);

        ink.fill(new Ellipse2D.Double(x0 - r0, y0 - r0, from, from));
        ink.fill(new Ellipse2D.Double(x1 - r1, y1 - r1, to, to));
        if (length > 0) {
            double nx = (y0 - y1) / length;
            double ny = (x1 - x0) / length;
            Path2D band = new Path2D.Double();
            band.moveTo(x0 + nx * r0, y0 + ny * r0);
            band.lineTo(x1 + nx * r1, y1 + ny * r1);
            band.lineTo(x1 - nx * r1, y1 - ny * r1);
            band.lineTo(x0 - nx * r0, y0 - ny * r0);
            band.closePath();
            ink.fill(band);
        }
    }
}
