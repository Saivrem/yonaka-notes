package org.dustyroom.notes.fe;

import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
final class WindowClosing extends WindowAdapter {
    private final Runnable close;

    @Override
    public void windowClosing(WindowEvent event) {
        close.run();
    }
}
