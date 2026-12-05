package org.dustyroom.notes;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import javax.swing.SwingUtilities;

import org.dustyroom.notes.fe.Appearance;
import org.dustyroom.notes.fe.NotebookWindow;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class YonakaNotes {
    static void main(String[] args) {
        Appearance.loadLanguage();
        SwingUtilities.invokeLater(() -> NotebookWindow.open(args));
    }
}
