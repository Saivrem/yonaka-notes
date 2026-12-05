package org.dustyroom.notes.support.page;

import java.awt.image.BufferedImage;
import java.io.IOException;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.NotebookFactory;
import org.dustyroom.notes.support.notebook.NotebookTestBase;
import org.dustyroom.notes.support.notebook.RasterChecks;

import static org.junit.jupiter.api.Assertions.*;

public abstract class FactoryTestBase extends NotebookTestBase {
    protected final Notebook blankNotebook() {
        return own(NotebookFactory.createBlank());
    }

    protected final void mark(Notebook book) throws IOException {
        resources.json("pages/factory/blank.json", PageCase.class).getSamples().get("blue").paint(book.getPage());
    }

    protected final void assertIndependentBlank(Notebook first, Notebook second) throws IOException {
        PageCase expected = resources.json("pages/factory/blank.json", PageCase.class);
        BufferedImage blank = second.getPage();
        assertNotSame(first.getPage(), blank);
        assertEquals(expected.getWidth(), blank.getWidth());
        assertEquals(expected.getHeight(), blank.getHeight());
        assertArrayEquals(new int[expected.getWidth() * expected.getHeight()], RasterChecks.pixels(blank));
        expected.getSamples().get("blue").assertMatches(first.getPage(), "first notebook");
    }
}
