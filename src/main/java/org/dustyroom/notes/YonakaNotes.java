package org.dustyroom.notes;

import javax.swing.SwingUtilities;

import org.dustyroom.notes.fe.Appearance;
import org.dustyroom.notes.fe.NotebookWindow;

public final class YonakaNotes {
    private YonakaNotes() {
    }

    static void main(String[] args) {
        Appearance.loadLanguage();
        SwingUtilities.invokeLater(() -> NotebookWindow.open(args));
    }
}
