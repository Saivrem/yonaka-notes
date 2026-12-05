package org.dustyroom.notes.fe;

import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.SwingUtilities;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
final class NotebookCloseHandler extends WindowAdapter {
    private final NotebookFiles files;
    private final Appearance appearance;

    @Override
    public void windowClosing(WindowEvent event) {
        files.requestQuit();
    }

    @Override
    public void windowClosed(WindowEvent event) {
        appearance.close();
        SwingUtilities.invokeLater(() -> System.exit(0));
    }
}
