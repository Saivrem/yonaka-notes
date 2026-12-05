package org.dustyroom.notes.fe;

import com.formdev.flatlaf.util.SystemInfo;
import java.awt.Desktop;
import java.awt.EventQueue;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;

/** Receives launch arguments and native open-document events until the window can handle them. */
public final class StartupFiles {
    private final Deque<Path> pending = new ArrayDeque<>();
    private Consumer<Path> open;

    StartupFiles(String... paths) {
        for (String path : paths) {
            pending.addLast(Path.of(path));
        }
    }

    public static StartupFiles listen(String... paths) {
        StartupFiles files = new StartupFiles(paths);
        if (SystemInfo.isMacOS) {
            System.setProperty("apple.laf.useScreenMenuBar", "true");
        }
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_OPEN_FILE)) {
            Desktop.getDesktop().setOpenFileHandler(event -> {
                for (File file : event.getFiles()) {
                    files.accept(file.toPath());
                }
            });
        }
        return files;
    }

    synchronized boolean hasFiles() {
        return !pending.isEmpty();
    }

    synchronized Path pollFirst() {
        return pending.pollFirst();
    }

    synchronized void accept(Path path) {
        pending.addLast(path);
        if (open == null) {
            return;
        }
        if (EventQueue.isDispatchThread()) {
            dispatch();
        } else {
            EventQueue.invokeLater(this::dispatch);
        }
    }

    synchronized void bind(Consumer<Path> handler) {
        open = handler;
        dispatch();
    }

    private synchronized void dispatch() {
        while (!pending.isEmpty()) {
            open.accept(pending.removeFirst());
        }
    }
}
