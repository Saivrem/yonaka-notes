package org.dustyroom.notes.fe;

import java.awt.*;
import javax.swing.Icon;
import javax.swing.UIManager;

enum ToolbarIcon implements Icon {
    HOME, SAVE, WIDTH, HEIGHT, WINDOW;

    public int getIconWidth() { return 24; }
    public int getIconHeight() { return 24; }

    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        Graphics2D pen = (Graphics2D) graphics.create();
        try {
            pen.translate(x, y);
            pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            pen.setColor(component.isEnabled() ? component.getForeground() : UIManager.getColor("Label.disabledForeground"));
            pen.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (this) {
                case HOME -> {
                    pen.drawPolyline(new int[]{2, 12, 22}, new int[]{11, 3, 11}, 3);
                    pen.drawPolyline(new int[]{5, 5, 10, 10, 14, 14, 19, 19},
                            new int[]{10, 21, 21, 15, 15, 21, 21, 10}, 8);
                }
                case SAVE -> {
                    pen.drawPolygon(new int[]{4, 16, 20, 20, 4}, new int[]{3, 3, 7, 21, 21}, 5);
                    pen.drawRect(7, 3, 7, 6);
                    pen.drawRect(7, 13, 10, 8);
                }
                case WIDTH, HEIGHT -> {
                    if (this == HEIGHT) {
                        pen.rotate(Math.PI / 2, 12, 12);
                    }
                    pen.drawLine(2, 6, 2, 18);
                    pen.drawLine(22, 6, 22, 18);
                    pen.drawLine(5, 12, 19, 12);
                    pen.drawPolyline(new int[]{8, 5, 8}, new int[]{9, 12, 15}, 3);
                    pen.drawPolyline(new int[]{16, 19, 16}, new int[]{9, 12, 15}, 3);
                }
                case WINDOW -> {
                    pen.drawRoundRect(2, 4, 20, 16, 2, 2);
                    pen.drawRect(8, 7, 8, 10);
                }
            }
        } finally {
            pen.dispose();
        }
    }
}
