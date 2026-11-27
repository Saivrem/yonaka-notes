package org.dustyroom.notes.be.services;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;

public final class InkPen {
    public static final int DEFAULT_WIDTH = 1;
    public static final int MAX_WIDTH = 64;

    private InkPen() {
    }

    public static void draw(BufferedImage page, Point start, Point end, int width) {
        if (width < 1 || width > MAX_WIDTH) {
            throw new IllegalArgumentException("Pen width must be between 1 and " + MAX_WIDTH);
        }

        Graphics2D ink = page.createGraphics();
        try {
            ink.setColor(Color.BLACK);
            ink.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            double offset = (width % 2) * 0.5;
            if (start.equals(end)) {
                double radius = width / 2.0;
                ink.fill(new Ellipse2D.Double(start.x + offset - radius, start.y + offset - radius, width, width));
            } else {
                ink.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                ink.draw(new Line2D.Double(start.x + offset, start.y + offset, end.x + offset, end.y + offset));
            }
        } finally {
            ink.dispose();
        }
    }
}
