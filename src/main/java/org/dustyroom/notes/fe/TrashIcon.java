package org.dustyroom.notes.fe;

import java.awt.*;
import javax.swing.Icon;
import javax.swing.UIManager;

final class TrashIcon implements Icon {
    public int getIconWidth() { return 24; }
    public int getIconHeight() { return 24; }

    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        paint(graphics, x, y, component.isEnabled() ? component.getForeground() : UIManager.getColor("Label.disabledForeground"));
    }

    void paint(Graphics graphics, int x, int y, Color ink) {
        Graphics2D pen = (Graphics2D) graphics.create();
        try {
            pen.translate(x, y);
            pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            pen.setColor(ink);
            pen.setStroke(new BasicStroke(1.5f));
            pen.drawRoundRect(7, 8, 10, 12, 2, 2);
            pen.drawLine(5, 6, 19, 6);
            pen.drawLine(10, 4, 14, 4);
            pen.drawLine(10, 11, 10, 17);
            pen.drawLine(14, 11, 14, 17);
        } finally {
            pen.dispose();
        }
    }
}
