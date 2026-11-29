package org.dustyroom.notes.fe;

import com.formdev.flatlaf.icons.FlatAbstractIcon;
import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics2D;

final class NewNotebookIcon extends FlatAbstractIcon {
    NewNotebookIcon() {
        super(19, 19, null);
    }

    @Override
    protected void paintIcon(Component component, Graphics2D graphics) {
        graphics.setColor(component.getForeground());
        graphics.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        graphics.drawRoundRect(2, 2, 15, 15, 3, 3);
        graphics.drawLine(6, 3, 6, 16);
        graphics.drawLine(9, 9, 14, 9);
        graphics.drawLine(12, 7, 12, 12);
    }
}
