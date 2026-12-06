package org.dustyroom.notes.fe;

import lombok.Value;
import java.awt.*;
import java.awt.geom.Path2D;
import javax.swing.Icon;
import org.dustyroom.notes.be.models.DrawingTool;

@Value
class ToolIcon implements Icon {
    // Selection operates on existing ink and has no drawing tool.
    static final ToolIcon SELECTION = new ToolIcon(null);
    DrawingTool tool;

    public int getIconWidth() { return 24; }
    public int getIconHeight() { return 24; }

    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        paint(graphics, x, y, component.getForeground());
    }

    void paint(Graphics graphics, int x, int y, Color color) {
        Graphics2D pen = (Graphics2D) graphics.create();
        try {
            pen.translate(x, y);
            pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            pen.setColor(color);
            pen.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (tool) {
                case null -> {
                    pen.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                            10, new float[]{3, 2}, 0));
                    pen.drawRect(3, 5, 18, 14);
                }
                case PEN -> {
                    outline(pen, 3, 21, 7, 9, 19, 3, 15, 16);
                    pen.drawLine(4, 20, 11, 13);
                    pen.fillOval(10, 11, 3, 3);
                }
                case PENCIL -> {
                    outline(pen, 3, 21, 5, 15, 17, 3, 21, 7, 9, 19);
                    pen.drawLine(14, 6, 18, 10);
                    pen.drawLine(5, 15, 9, 19);
                }
                case BRUSH -> {
                    outline(pen, 10, 12, 19, 2, 21, 4, 13, 15);
                    Path2D bristles = new Path2D.Double();
                    bristles.moveTo(10, 11);
                    bristles.curveTo(5, 12, 8, 17, 2, 21);
                    bristles.curveTo(8, 22, 15, 18, 14, 14);
                    bristles.closePath();
                    pen.fill(bristles);
                }
                case HIGHLIGHTER -> {
                    outline(pen, 5, 14, 15, 3, 21, 9, 11, 20);
                    outline(pen, 5, 14, 3, 21, 8, 21, 11, 20);
                }
                case ERASER -> {
                    outline(pen, 3, 14, 14, 3, 21, 10, 11, 20, 8, 20);
                    pen.drawLine(8, 9, 16, 17);
                    pen.drawLine(11, 20, 22, 20);
                }
            }
        } finally {
            pen.dispose();
        }
    }

    private static void outline(Graphics2D pen, int... points) {
        Path2D shape = new Path2D.Double();
        shape.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            shape.lineTo(points[i], points[i + 1]);
        }
        shape.closePath();
        pen.draw(shape);
    }
}
