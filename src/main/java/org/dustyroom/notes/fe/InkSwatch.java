package org.dustyroom.notes.fe;

import lombok.Value;
import java.awt.*;
import javax.swing.Icon;

@Value
class InkSwatch implements Icon {
    Color color;

    public int getIconWidth() { return 24; }
    public int getIconHeight() { return 24; }

    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        Graphics2D pen = (Graphics2D) graphics.create();
        try {
            pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            pen.setColor(color);
            pen.fillOval(x + 2, y + 2, 20, 20);
            pen.setColor(component.getForeground());
            pen.drawOval(x + 2, y + 2, 20, 20);
        } finally {
            pen.dispose();
        }
    }
}
