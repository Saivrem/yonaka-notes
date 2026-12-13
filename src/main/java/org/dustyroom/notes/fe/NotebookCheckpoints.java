package org.dustyroom.notes.fe;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.persistence.NotebookDraft;

/** Captures on the EDT and writes to the profile's single recovery file on the Save executor. */
final class NotebookCheckpoints {
    private static final int INTERVAL = 60_000;
    private final NotebookDraft draft;
    private final Executor writer;
    private final Executor cleanup;
    private final Supplier<Notebook> current;
    private final Predicate<Notebook> needsSave;
    private final BooleanSupplier canCapture;
    private final Consumer<Throwable> onFailure;
    private final Timer timer = new Timer(INTERVAL, event -> checkpoint());
    private Notebook changedDocument;

    // Writer and EDT exchange ownership here. TIFF I/O never holds this monitor.
    private long sequence;
    // Only the serial writer publishes a checkpoint or discards a saved revision.
    private long published;
    private Notebook pendingDocument;
    private Notebook pendingSnapshot;
    private Notebook writing;

    NotebookCheckpoints(NotebookDraft draft, Executor writer, Executor cleanup, Supplier<Notebook> current,
                        Predicate<Notebook> needsSave, BooleanSupplier canCapture, Consumer<Throwable> onFailure) {
        this.draft = draft;
        this.writer = writer;
        this.cleanup = cleanup;
        this.current = current;
        this.needsSave = needsSave;
        this.canCapture = canCapture;
        this.onFailure = onFailure;
        timer.setRepeats(false);
    }

    void changed() {
        changedDocument = current.get();
        if (changedDocument != null && !timer.isRunning()) {
            timer.setInitialDelay(INTERVAL);
            timer.start();
        }
    }

    void stop() {
        timer.stop();
        changedDocument = null;
    }

    synchronized boolean owns(Notebook document) {
        return document != null && (draft.owns(document) || pendingDocument == document || writing == document);
    }

    synchronized long checkpointMark() {
        return sequence;
    }

    CompletableFuture<Void> checkpoint() {
        timer.stop();
        Notebook document = current.get();
        if (document == null || document != changedDocument) {
            changedDocument = null;
            return CompletableFuture.completedFuture(null);
        }
        if (!canCapture.getAsBoolean()) {
            // The deadline has passed. Capture as soon as an ongoing gesture or command finishes.
            timer.setInitialDelay(250);
            timer.start();
            return CompletableFuture.completedFuture(null);
        }
        changedDocument = null;
        if (!needsSave.test(document) && !owns(document)) {
            return CompletableFuture.completedFuture(null);
        }

        Notebook snapshot = document.snapshot();
        long ticket;
        synchronized (this) {
            releasePending();
            pendingDocument = document;
            pendingSnapshot = snapshot;
            ticket = sequence;
        }
        // A replacement goes behind intervening explicit Saves. An obsolete ticket retains no image.
        try {
            return CompletableFuture.runAsync(() -> writePending(ticket), writer);
        } catch (RuntimeException failure) {
            synchronized (this) {
                releasePending();
            }
            onFailure.accept(failure);
            changed();
            return CompletableFuture.failedFuture(failure);
        }
    }

    private void releasePending() {
        sequence++;
        if (pendingSnapshot != null) {
            cleanup.execute(pendingSnapshot::close);
            pendingSnapshot = null;
            pendingDocument = null;
        }
    }

    private void writePending(long ticket) {
        Notebook document;
        Notebook snapshot;
        synchronized (this) {
            if (sequence != ticket) {
                return;
            }
            document = pendingDocument;
            snapshot = pendingSnapshot;
            writing = document;
            pendingDocument = null;
            pendingSnapshot = null;
        }
        try {
            writeSnapshot(document, snapshot, ticket);
        } catch (IOException | RuntimeException failure) {
            SwingUtilities.invokeLater(() -> {
                if (current.get() == document) {
                    onFailure.accept(failure);
                    changed();
                }
            });
        } finally {
            synchronized (this) {
                writing = null;
            }
        }
    }

    private void writeSnapshot(Notebook document, Notebook snapshot, long ticket) throws IOException {
        try (snapshot) {
            draft.writeSnapshot(document, snapshot);
            published = ticket;
        }
    }

    CompletableFuture<Void> flush(Notebook document) {
        stop();
        Notebook snapshot = document.snapshot();
        long ticket;
        synchronized (this) {
            releasePending();
            ticket = sequence;
        }
        try {
            return CompletableFuture.runAsync(() -> {
                try {
                    writeSnapshot(document, snapshot, ticket);
                } catch (IOException failure) {
                    throw new CompletionException(failure);
                }
            }, writer);
        } catch (RuntimeException failure) {
            snapshot.close();
            return CompletableFuture.failedFuture(failure);
        }
    }

    void discard(Notebook document) throws IOException {
        draft.discard(document);
    }

    void discardSaved(Notebook document, long mark) throws IOException {
        if (published <= mark) {
            draft.discard(document);
        }
    }
}
