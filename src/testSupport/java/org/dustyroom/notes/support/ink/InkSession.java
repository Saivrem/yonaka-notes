package org.dustyroom.notes.support.ink;

import java.io.IOException;
import java.nio.file.Path;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.NotebookDocuments;

@Getter(AccessLevel.PACKAGE)
@AllArgsConstructor(access = AccessLevel.PACKAGE)
public final class InkSession {
    @Setter(AccessLevel.PACKAGE)
    private Notebook notebook;
    private final Path file;

    public void undo() throws IOException {
        notebook.undo();
    }

    public void redo() throws IOException {
        notebook.redo();
    }

    public void append() throws IOException {
        notebook.append();
    }

    public void saveAs() throws IOException {
        NotebookDocuments.save(notebook, file, true);
    }

    public void save() throws IOException {
        NotebookDocuments.save(notebook, file, false);
    }
}
