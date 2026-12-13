package org.dustyroom.notes.fe;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.io.Publication;
import org.dustyroom.notes.be.models.Notebook;

/** One publication. Repeated Save commands can share it until the page, revision or draft changes. */
@RequiredArgsConstructor
final class NotebookSave {
    final long number;
    final long draftMark;
    final Notebook owner;
    final Notebook snapshot;
    final Publication publication;
    final long inkBytes;
    final CompletableFuture<Void> published = new CompletableFuture<>();
    boolean failed;
    // Only the writer observes publication and retires the drafts superseded on departure.
    boolean written;
    long retireThrough;

    long draftLimit() {
        return Math.max(draftMark, retireThrough);
    }

    Path path() {
        return publication.getPath();
    }

    /** Windows Path.equals folds case even before the destination directory exists. */
    boolean targets(Path path) {
        return path().toString().equals(path.toString());
    }

    boolean covers(long checkpoint) {
        return draftMark == checkpoint && owner.currentIndex() == snapshot.currentIndex()
                && owner.matchesSnapshot(snapshot);
    }
}
