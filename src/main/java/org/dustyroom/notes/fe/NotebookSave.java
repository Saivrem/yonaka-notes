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
    final Path target;
    final Publication publication;
    final long inkBytes;
    final CompletableFuture<Void> published = new CompletableFuture<>();
    boolean failed;

    boolean covers(long checkpoint) {
        return draftMark == checkpoint && owner.currentIndex() == snapshot.currentIndex()
                && owner.matchesSnapshot(snapshot);
    }
}
