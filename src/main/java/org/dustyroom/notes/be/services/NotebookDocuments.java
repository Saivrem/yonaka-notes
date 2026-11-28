package org.dustyroom.notes.be.services;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import org.dustyroom.notes.be.io.TiffWriter;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.persistence.PaperStore;

public final class NotebookDocuments {
    private NotebookDocuments() {
    }

    public static void save(Notebook notebook, Path target, PaperStore papers, boolean saveAs) throws IOException {
        if (saveAs) {
            UUID id = UUID.randomUUID();
            papers.copy(notebook.id(), id);
            try {
                TiffWriter.save(notebook, target, id);
            } catch (IOException | RuntimeException failure) {
                try {
                    papers.forget(id);
                } catch (IOException cleanup) {
                    failure.addSuppressed(cleanup);
                }
                throw failure;
            }
            notebook.setId(id);
        } else {
            TiffWriter.save(notebook, target);
        }
        notebook.savedTo(target);
    }
}
