package org.dustyroom.notes.support.tiff;

import java.io.IOException;
import java.nio.file.Path;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.ink.InkPixels;
import org.dustyroom.notes.support.notebook.NotebookTestBase;
import org.dustyroom.notes.support.notebook.RasterChecks;

public abstract class TiffTestBase extends NotebookTestBase {
    protected final PaperFiles paperFiles() {
        return resource(PaperFiles.class, () -> new PaperFiles(workspace, getProfile().papers()));
    }

    protected final Path install(String fixture) throws IOException {
        return resources.copy(fixture, workspace.resolve(Path.of(fixture).getFileName()));
    }

    protected final Notebook saveAndReopen(Notebook book, Path file, boolean saveAs) throws IOException {
        NotebookDocuments.save(book, file, saveAs);
        closeNotebook(book);
        return openNotebook(file);
    }

    protected final void assertPage(String fixture, Notebook book) throws IOException {
        RasterChecks.assertPixels(resources.image(fixture), book.getPage(), fixture);
    }

    protected final void assertInk(String fixture, Notebook book) throws IOException {
        resources.json(fixture, InkPixels.class).assertMatches(book.getPage(), fixture);
    }
}
