package org.dustyroom.notes.fe;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.InkMove;

final class InkSelection {
    private Rectangle frame = new Rectangle();
    private Point anchor;
    private boolean moving;
    private int dx;
    private int dy;

    void press(Point point) {
        moving = frame.contains(point);
        anchor = point;
        if (!moving) {
            frame = new Rectangle(point.x, point.y, 1, 1);
        }
    }

    void drag(Point point, Rectangle bounds) {
        if (anchor == null) {
            return;
        }
        if (moving) {
            dx = point.x - anchor.x;
            dy = point.y - anchor.y;
        } else {
            int x = Math.clamp(point.x, 0, bounds.width - 1);
            int y = Math.clamp(point.y, 0, bounds.height - 1);
            frame = new Rectangle(Math.min(anchor.x, x), Math.min(anchor.y, y),
                    Math.abs(anchor.x - x) + 1, Math.abs(anchor.y - y) + 1);
        }
    }

    boolean release(Notebook notebook) {
        boolean moved = moving && (dx != 0 || dy != 0);
        if (moved) {
            notebook.moveInk(frame, dx, dy);
            frame.translate(dx, dy);
            frame = frame.intersection(notebook.getPage().getRaster().getBounds());
        }
        anchor = null;
        cancelDrag();
        return moved;
    }

    void cancelDrag() {
        if (anchor != null && !moving) {
            frame = new Rectangle();
        }
        anchor = null;
        moving = false;
        dx = 0;
        dy = 0;
    }

    void reset() {
        cancelDrag();
        frame = new Rectangle();
    }

    Rectangle bounds() {
        return new Rectangle(frame);
    }

    boolean dragging() {
        return anchor != null;
    }

    void paintInk(Graphics2D sheet, BufferedImage ink) {
        if (!moving || (dx == 0 && dy == 0)) {
            sheet.drawImage(ink, 0, 0, null);
            return;
        }
        Rectangle destination = new Rectangle(frame);
        destination.translate(dx, dy);
        destination = destination.intersection(ink.getRaster().getBounds());
        Graphics2D outside = (Graphics2D) sheet.create();
        try {
            Area unchanged = new Area(ink.getRaster().getBounds());
            unchanged.subtract(new Area(frame));
            unchanged.subtract(new Area(destination));
            outside.clip(unchanged);
            outside.drawImage(ink, 0, 0, null);
        } finally {
            outside.dispose();
        }
        Rectangle visible = destination;
        Rectangle clip = sheet.getClipBounds();
        if (clip != null) {
            visible = destination.intersection(clip);
        }
        if (!visible.isEmpty()) {
            BufferedImage preview;
            if (ink.getColorModel().hasAlpha()) {
                preview = InkMove.render(ink, visible, frame, destination, dx, dy);
            } else {
                preview = ink.getSubimage(visible.x - dx, visible.y - dy, visible.width, visible.height);
            }
            sheet.drawImage(preview, visible.x, visible.y, null);
        }
    }

    void paintFrame(Graphics2D graphics, double scaleX, double scaleY) {
        if (frame.isEmpty()) {
            return;
        }
        Rectangle2D outline = new Rectangle2D.Double((frame.x + dx) * scaleX, (frame.y + dy) * scaleY,
                frame.width * scaleX, frame.height * scaleY);
        graphics.setColor(Color.WHITE);
        graphics.draw(outline);
        graphics.setColor(Color.BLACK);
        graphics.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10,
                new float[]{4, 4}, 0));
        graphics.draw(outline);
    }
}
