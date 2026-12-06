package org.dustyroom.notes.fe;

import java.awt.*;
import javax.swing.*;
import org.dustyroom.notes.be.models.DrawingTool;

final class ToolChoice extends JMenuItem {
    private final ToolIcon glyph;

    ToolChoice(DrawingTool tool) {
        this(new ToolIcon(tool));
    }

    ToolChoice(ToolIcon glyph) {
        this.glyph = glyph;
        setPreferredSize(new Dimension(44, 44));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D row = (Graphics2D) graphics.create();
        try {
            row.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            boolean highlighted = isArmed() || isFocusOwner();
            Color accent = UIManager.getColor("List.selectionBackground");
            Color foreground = highlighted ? UIManager.getColor("List.selectionForeground") : getForeground();
            row.setColor(getBackground());
            row.fillRect(0, 0, getWidth(), getHeight());
            if (highlighted) {
                row.setColor(accent);
                row.fillRoundRect(2, 2, getWidth() - 4, getHeight() - 4, 8, 8);
            }
            if (isSelected()) {
                row.setColor(highlighted ? foreground : accent);
                row.setStroke(new BasicStroke(1.7f));
                row.drawRoundRect(3, 3, getWidth() - 7, getHeight() - 7, 8, 8);
            }
            glyph.paint(row, (getWidth() - glyph.getIconWidth()) / 2,
                    (getHeight() - glyph.getIconHeight()) / 2, foreground);
        } finally {
            row.dispose();
        }
    }
}
