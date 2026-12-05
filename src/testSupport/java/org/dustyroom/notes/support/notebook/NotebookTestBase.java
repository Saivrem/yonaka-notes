package org.dustyroom.notes.support.notebook;

import java.io.IOException;
import java.nio.file.Path;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.support.ProfileTestBase;

public abstract class NotebookTestBase extends ProfileTestBase {
    protected final Notebook createNotebook(String spec) throws IOException {
        Dimensions size = resources.json(spec, Dimensions.class);
        return createNotebook(size.getWidth(), size.getHeight());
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

    protected final void assertByExpected(String fixture, Notebook notebook) throws IOException {
        ExpectedNotebook expected = resources.json(fixture, ExpectedNotebook.class);
        resources.assertByExpected(expected.getMetadata(), NotebookInfo.class, notebook.getInfo());
        RasterChecks.assertPages(resources, expected.getPages(), notebook);
    }
}
