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
}
