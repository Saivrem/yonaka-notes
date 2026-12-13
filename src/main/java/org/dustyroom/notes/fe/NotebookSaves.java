package org.dustyroom.notes.fe;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.swing.SwingUtilities;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.io.Publication;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.utils.DocumentPaths;

/** The EDT tracks pending publications. Only the writer accesses stalled writes. */
@RequiredArgsConstructor
final class NotebookSaves {
    final ExecutorService writer = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("notebook-save").factory());
    private final NotebookFiles files;
    final long inkBudget;
    private final List<NotebookSave> pending = new ArrayList<>();
    private final List<NotebookSave> stalled = new ArrayList<>();
    private final Set<NotebookSave> failedWrites = new HashSet<>();

    NotebookSave latest(Notebook owner) {
        for (NotebookSave save : pending.reversed()) {
            if (save.owner == owner && !save.published.isCancelled() && !failed(save.path())) {
                return save;
            }
        }
        return null;
    }

    List<Path> paths() {
        Map<String, Path> paths = new LinkedHashMap<>();
        for (NotebookSave save : pending) {
            Path path = save.path();
            paths.put(path.toString(), path);
        }
        return List.copyOf(paths.values());
    }

    CompletableFuture<Void> publication(Path path) {
        for (NotebookSave save : pending.reversed()) {
            if (save.targets(path)) {
                return save.published;
            }
        }
        return CompletableFuture.completedFuture(null);
    }

    boolean fits(long inkBytes) {
        long available = inkBudget;
        for (NotebookSave save : pending) {
            available -= save.inkBytes;
        }
        return inkBytes <= available;
    }

    void add(NotebookSave save) {
        pending.add(save);
        writer.execute(() -> write(save));
        files.pendingChanged();
    }

    private void write(NotebookSave save) {
        try {
            boolean blocked = stalled.stream()
                                     .anyMatch(earlier -> DocumentPaths.mayShareDestination(earlier.path(), save.path()));
            if (blocked) {
                stalled.add(save);
                return;
            }

            List<String> warnings = files.writeDocument(save);
            save.written = true;
            // Release ink before returning its budget, even when file cleanup is backlogged.
            save.snapshot.releaseSnapshotImages();
            SwingUtilities.invokeLater(() -> files.whenDocumentIdle(() -> {
                files.saved(save, warnings);
                pending.remove(save);
                files.release(save.snapshot);
                save.published.complete(null);
                files.pendingChanged();
            }));
        } catch (Exception | OutOfMemoryError failure) {
            stalled.add(save);
            failedWrites.add(save);
            SwingUtilities.invokeLater(() -> {
                save.failed = true;
                files.saveFailed(save, failure);
            });
        }
    }

    boolean failed(Path path) {
        return pending.stream()
                      .anyMatch(save -> save.failed && save.targets(path));
    }

    boolean failedElsewhere(Path path, Notebook current) {
        return pending.stream()
                      .anyMatch(save -> save.failed && save.owner != current && save.targets(path));
    }

    boolean reserved(Path path) {
        return pending.stream()
                      .anyMatch(save -> save.targets(path));
    }

    boolean hasOwner(Notebook owner) {
        return pending.stream()
                      .anyMatch(save -> save.owner == owner);
    }

    boolean hasFailures() {
        return pending.stream()
                      .anyMatch(save -> save.failed);
    }

    void retry(Path path) {
        resolve(path, false);
    }

    /** Reserve the new name on the EDT. The writer transfers the snapshots in their original order. */
    void redirect(Path path, Publication destination) {
        Map<NotebookSave, NotebookSave> redirects = new HashMap<>();
        pending.replaceAll(save -> {
            if (!save.targets(path)) {
                return save;
            }
            NotebookSave replacement = new NotebookSave(save.number, save.draftMark, save.owner,
                    save.snapshot, destination, save.inkBytes);
            redirects.put(save, replacement);
            return replacement;
        });
        writer.execute(() -> {
            UUID id = UUID.randomUUID();
            stalled.replaceAll(save -> {
                NotebookSave replacement = redirects.get(save);
                if (replacement == null) {
                    return save;
                }
                failedWrites.remove(save);
                save.published.cancel(false);
                replacement.retireThrough = save.retireThrough;
                replacement.snapshot.setId(id);
                return replacement;
            });
            resume(destination.getPath());
        });
        files.pendingChanged();
    }

    void discard(Path path) {
        resolve(path, true);
    }

    private void resolve(Path path, boolean discard) {
        for (NotebookSave save : pending) {
            if (save.targets(path)) {
                save.failed = false;
                if (discard) {
                    // Quit still drains the writer, but must no longer rely on this publication.
                    save.published.cancel(false);
                }
            }
        }
        writer.execute(() -> resume(path));
    }

    private void resume(Path path) {
        List<NotebookSave> waiting = List.copyOf(stalled);
        List<NotebookSave> abandoned = new ArrayList<>();
        stalled.clear();
        for (NotebookSave save : waiting) {
            if (failedWrites.contains(save) && !save.targets(path)) {
                stalled.add(save);
                continue;
            }
            failedWrites.remove(save);
            if (save.published.isCancelled()) {
                save.snapshot.releaseSnapshotImages();
                abandoned.add(save);
            } else {
                // Recheck in FIFO order. An uncertain alias can resume once its blocker is gone.
                write(save);
            }
        }
        if (!abandoned.isEmpty()) {
            SwingUtilities.invokeLater(() -> {
                pending.removeAll(abandoned);
                for (NotebookSave save : abandoned) {
                    files.releaseDiscarded(save);
                }
                files.pendingChanged();
            });
        }
    }
}
