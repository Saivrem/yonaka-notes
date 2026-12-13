package org.dustyroom.notes.be.services;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.io.Publication;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.io.TiffWriter;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.persistence.NotebookDraft;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.be.persistence.RecentNotebooks;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class NotebookDocuments {
    public static Notebook open(Path path, NotebookDraft draft, PaperStore papers, RecentNotebooks recent)
            throws IOException {
        if (draft != null) {
            draft.checkDocumentPath(path);
        }

        Notebook notebook = TiffReader.open(path, papers);
        try {
            notebook.pinSource();
            restorePosition(notebook, recent);
            return notebook;
        } catch (IOException | RuntimeException failure) {
            notebook.close();
            throw failure;
        }
    }

    private static void restorePosition(Notebook notebook, RecentNotebooks recent) throws IOException {
        int savedPage;
        try {
            savedPage = recent.savedPage(notebook.getId());
        } catch (IOException failure) {
            System.getLogger(NotebookDocuments.class.getName()).log(System.Logger.Level.WARNING,
                    "Could not read the saved notebook position", failure);
            return;
        }

        int index = Math.clamp(savedPage, 0, notebook.pageCount() - 1);
        if (index != notebook.currentIndex()) {
            notebook.select(index);
        }
    }

    public static void save(Notebook notebook, Path target, Publication publication) throws IOException {
        TiffWriter.saveDocument(notebook, target, notebook.getId(), publication);
    }

    public static void save(Notebook notebook, Path target, boolean saveAs) throws IOException {
        UUID id = saveAs ? UUID.randomUUID() : notebook.getId();
        TiffWriter.saveDocument(notebook, target, id, Publication.REPLACE);
        if (saveAs) {
            notebook.setId(id);
        }
    }
}
