package org.dustyroom.notes.fe;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.prefs.Preferences;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.persistence.RecentNotebook;
import org.dustyroom.notes.be.persistence.RecentNotebooks;

/** Orders library reads and writes from the first startup scan through Quit. */
@RequiredArgsConstructor
final class NotebookLibrary implements AutoCloseable {
    @Getter
    private final RecentNotebooks store;
    private final Preferences settings;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("home-files").factory());

    CompletableFuture<List<RecentNotebook>> list() {
        return submit(() -> store.entries(NotebookFolder.selected(settings)));
    }

    <T> CompletableFuture<T> submit(Callable<T> operation) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return operation.call();
            } catch (Exception failure) {
                throw new CompletionException(failure);
            }
        }, worker);
    }

    @Override
    public void close() {
        worker.close();
    }
}
