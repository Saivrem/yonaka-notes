package org.dustyroom.notes.be.services;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;

public final class InkPen {
    private InkPen() {
    }

    public static void draw(BufferedImage page, Point start, Point end) {
        Graphics2D ink = page.createGraphics();
        try {
            ink.setColor(Color.BLACK);
            ink.drawLine(start.x, start.y, end.x, end.y);
        } finally {
            ink.dispose();
        }
    }
}
