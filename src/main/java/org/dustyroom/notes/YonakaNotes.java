package org.dustyroom.notes;

import javax.swing.SwingUtilities;
import org.dustyroom.notes.fe.NotebookWindow;

public final class YonakaNotes {
    private YonakaNotes() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(NotebookWindow::open);
    }
}
