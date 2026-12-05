package org.dustyroom.notes.fe;

import javax.swing.BorderFactory;
import javax.swing.JTextArea;
import javax.swing.UIManager;

final class HomeCardDescription extends JTextArea {
    HomeCardDescription(String summary) {
        super(summary);
        setEditable(false);
        setFocusable(false);
        setLineWrap(true);
        setWrapStyleWord(true);
        setBackground(UIManager.getColor("ToolTip.background"));
        setForeground(UIManager.getColor("ToolTip.foreground"));
        setFont(UIManager.getFont("ToolTip.font"));
        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEtchedBorder(),
                BorderFactory.createEmptyBorder(5, 7, 5, 7)));
        setVisible(false);
    }

    @Override
    public boolean contains(int x, int y) {
        return false;
    }
}
