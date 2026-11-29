package org.dustyroom.notes.fe;

import java.awt.*;
import javax.swing.*;
import org.dustyroom.notes.fe.i18n.UiText;

final class EditorButton {
    static final int TOOL_HEIGHT = 38;
    static final int STATUS_HEIGHT = 24;

    private EditorButton() {}

    static void size(JButton button) {
        button.setMargin(new Insets(2, 2, 2, 2));
        button.setPreferredSize(new Dimension(48, TOOL_HEIGHT));
    }

    static void compact(JButton button) {
        button.setMargin(new Insets(0, 2, 0, 2));
        button.setPreferredSize(new Dimension(34, STATUS_HEIGHT));
    }

    static JButton history(Action action, boolean redo) {
        JButton button = new JButton(action);
        button.setHideActionText(true);
        button.setIcon(new HistoryIcon(redo));
        compact(button);
        UiText.bind(button, "description", target -> {
            String name = (String) action.getValue(Action.NAME);
            target.setToolTipText(name);
            target.getAccessibleContext().setAccessibleName(name);
        });
        return button;
    }

    private record HistoryIcon(boolean redo) implements Icon {
        public int getIconWidth() { return 18; }
        public int getIconHeight() { return 18; }

        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics2D pen = (Graphics2D) graphics.create();
            try {
                pen.translate(x, y);
                pen.scale(0.75, 0.75);
                if (redo) {
                    pen.translate(24, 0);
                    pen.scale(-1, 1);
                }
                pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                pen.setColor(component.isEnabled() ? component.getForeground() : UIManager.getColor("Label.disabledForeground"));
                pen.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                pen.drawLine(4, 9, 9, 4);
                pen.drawLine(4, 9, 9, 14);
                pen.drawLine(4, 9, 13, 9);
                pen.drawArc(6, 9, 14, 14, 0, 90);
                pen.drawLine(20, 16, 20, 19);
            } finally {
                pen.dispose();
            }
        }
    }
}
