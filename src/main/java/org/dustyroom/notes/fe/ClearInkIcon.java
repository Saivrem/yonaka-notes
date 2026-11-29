package org.dustyroom.notes.fe;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.Icon;

final class ClearInkIcon implements Icon {
    @Override
    public int getIconWidth() {
        return 24;
    }

    @Override
    public int getIconHeight() {
        return 24;
    }

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        Graphics2D pen = (Graphics2D) graphics.create();
        try {
            pen.translate(x, y);
            pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            pen.setColor(component.getForeground());
            pen.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            pen.drawPolyline(new int[]{9, 4, 4, 15, 18, 18}, new int[]{21, 21, 3, 3, 6, 9}, 6);
            pen.drawLine(7, 8, 13, 8);
            pen.drawLine(7, 12, 10, 12);
            pen.drawPolygon(new int[]{10, 16, 21, 15, 13, 10}, new int[]{17, 11, 15, 21, 21, 18}, 6);
            pen.drawLine(13, 14, 18, 18);
        } finally {
            pen.dispose();
        }
    }
}
