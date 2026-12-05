package org.dustyroom.notes;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import javax.swing.SwingUtilities;

import org.dustyroom.notes.fe.Appearance;
import org.dustyroom.notes.fe.NotebookWindow;
import org.dustyroom.notes.fe.StartupFiles;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class YonakaNotes {
    static void main(String[] args) {
        StartupFiles files = StartupFiles.listen(args);
        Appearance.loadLanguage();
        SwingUtilities.invokeLater(() -> NotebookWindow.open(files));
    }
}
