package org.dustyroom.notes.support.notebook;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.support.ProfileTestBase;

public abstract class NotebookTestBase extends ProfileTestBase {
    private record Dimensions(int width, int height) {}

    protected final Notebook createNotebook(String spec) throws IOException {
        Dimensions size = resources.json(spec, Dimensions.class);
        return createNotebook(size.width(), size.height());
    }

    protected final Notebook createNotebook(int width, int height) {
        return own(Notebook.blank(width, height));
    }

    protected final Notebook openNotebook(Path file) throws IOException {
        return own(TiffReader.open(file));
    }

    protected final void closeNotebook(Notebook notebook) {
        notebook.close();
        release(notebook);
    }

    protected final Notebook openNotebook(Path file, NotebookProfile source) throws IOException {
        return own(TiffReader.open(file, source.papers()));
    }

    private record ExpectedNotebook(String metadata, List<String> pages) {}

    protected final void assertByExpected(String fixture, Notebook notebook) throws IOException {
        ExpectedNotebook expected = resources.json(fixture, ExpectedNotebook.class);
        resources.assertByExpected(expected.metadata(), NotebookInfo.class, notebook.info());
        RasterChecks.assertPages(resources, expected.pages(), notebook);
    }
}
