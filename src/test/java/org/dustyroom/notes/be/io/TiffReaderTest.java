package org.dustyroom.notes.be.io;

import java.awt.Point;
import java.io.IOException;
import java.nio.file.Path;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.InkPen;
import org.dustyroom.notes.support.tiff.TiffTestBase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.*;

class TiffReaderTest extends TiffTestBase {
    @Test
    void opensOnTheFirstPageAndRetainsOriginalPageDimensions() throws IOException {
        Path file = install("tiff/two-pages.tif");
        Notebook book = openNotebook(file);
        assertEquals(2, book.pageCount());
        assertPage("tiff/first-page.png", book);
        assertThrows(IOException.class, () -> TiffWriter.save(book.getPage(), file));
        resources.assertBytes("tiff/two-pages.tif", file);

        book.select(1);
        assertPage("tiff/second-page.png", book);
    }

    @Test
    void acceptsBlackInkOnPagesWithNoBlackPaletteEntry() throws IOException {
        Notebook book = openNotebook(install("tiff/bright-palette.tif"));
        InkPen.draw(book.getPage(), new Point(1, 1), new Point(4, 1), 1);
        assertInk("tiff/indexed-ink.json", book);
    }

    @Test
    void rejectsMissingFile() {
        assertThrows(IOException.class, () -> openNotebook(workspace.resolve("missing.tif")));
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/tiff/unreadable.csv", numLinesToSkip = 1)
    void rejectsUnreadableTiff(String reason, String fixture) throws IOException {
        Path path = workspace.resolve("invalid.tif");
        resources.copy(fixture, path);
        assertThrows(IOException.class, () -> openNotebook(path));
    }
}
