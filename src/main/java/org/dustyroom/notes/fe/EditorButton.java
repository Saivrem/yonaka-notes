package org.dustyroom.notes.fe;

import java.awt.*;
import javax.swing.*;
import org.dustyroom.notes.fe.i18n.UiText;

final class EditorButton {
    static final int TOOL_HEIGHT = 38;

    private EditorButton() {}

    static void size(JButton button, int width) {
        button.setMargin(new Insets(2, 2, 2, 2));
        button.setPreferredSize(new Dimension(width, TOOL_HEIGHT));
    }

    static JButton history(Action action, boolean redo) {
        JButton button = new JButton(action);
        button.setHideActionText(true);
        button.setIcon(new HistoryIcon(redo));
        size(button, TOOL_HEIGHT);
        UiText.bind(button, "description", target -> {
            String name = (String) action.getValue(Action.NAME);
            target.setToolTipText(name);
            target.getAccessibleContext().setAccessibleName(name);
        });
        return button;
    }

    private record HistoryIcon(boolean redo) implements Icon {
        public int getIconWidth() { return 24; }
        public int getIconHeight() { return 24; }

        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics2D pen = (Graphics2D) graphics.create();
            try {
                pen.translate(x, y);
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
