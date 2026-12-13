package org.dustyroom.notes.fe;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import lombok.Getter;
import org.dustyroom.notes.be.io.Publication;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.persistence.NotebookDraft;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.be.persistence.RecentNotebook;
import org.dustyroom.notes.be.services.NotebookDocuments;

/** Starts reading the initial document or library while Swing creates the window. */
final class NotebookLaunch {
    @Getter
    private final NotebookDraft draft;
    @Getter
    private volatile Path path;
    @Getter
    private Publication publication;
    @Getter
    private final CompletableFuture<Notebook> result;
    @Getter
    private CompletableFuture<List<RecentNotebook>> listing;

    NotebookLaunch(NotebookDraft draft, NotebookLibrary library, PaperStore papers, StartupFiles requests) {
        this.draft = draft;
        result = library.submit(() -> {
            Notebook restored = draft.restore();
            if (restored != null) {
                return restored;
            }

            path = requests.pollFirst();
            if (path != null) {
                publication = Publication.inspect(path);
                path = publication.getPath();
                return NotebookDocuments.open(path, draft, papers, library.getStore());
            }

            // Hand the window its route immediately. The cards load next on the same queue.
            listing = library.list();
            return null;
        });
    }

    boolean hasDocumentRequest() {
        return path != null;
    }
}
