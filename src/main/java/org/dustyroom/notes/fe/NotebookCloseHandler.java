package org.dustyroom.notes.fe;

import com.formdev.flatlaf.util.SystemInfo;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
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
        scheduleExit(SystemInfo.isMacOS, () -> System.exit(0));
    }

    static void scheduleExit(boolean mac, Runnable exit) {
        if (!mac) {
            SwingUtilities.invokeLater(exit);
            return;
        }

        // Keep the JVM alive after the last window closes so AppKit can process pending pen events.
        ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(
                Thread.ofPlatform().name("stylus-exit").daemon(false).factory());
        timer.schedule(exit, 1, TimeUnit.SECONDS);
        timer.shutdown();
    }
}
