package org.dustyroom.notes.fe;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.dustyroom.notes.support.editor.Edt;

import static org.junit.jupiter.api.Assertions.*;

final class ExitProbe {
    private final CompletableFuture<Thread> exited = new CompletableFuture<>();
    private Thread edt;
    private long started;
    private long elapsed;
    private boolean exitedDuringCall;

    void schedule(boolean mac) throws Exception {
        Edt.run(() -> {
            edt = Thread.currentThread();
            started = System.nanoTime();
            NotebookCloseHandler.scheduleExit(mac, this::onExit);
            exitedDuringCall = exited.isDone();
        });
    }

    private void onExit() {
        elapsed = System.nanoTime() - started;
        exited.complete(Thread.currentThread());
    }

    void assertDelayedOnNonDaemonThread() throws Exception {
        Thread thread = exited.get(30, TimeUnit.SECONDS);
        assertNotSame(edt, thread);
        assertFalse(thread.isDaemon());
        assertTrue(elapsed >= TimeUnit.SECONDS.toNanos(1), () -> "Exit after " + elapsed + " ns");
    }

    void assertQueuedOnEdt() throws Exception {
        assertFalse(exitedDuringCall);
        Edt.run(() -> assertSame(edt, exited.getNow(null)));
    }
}
