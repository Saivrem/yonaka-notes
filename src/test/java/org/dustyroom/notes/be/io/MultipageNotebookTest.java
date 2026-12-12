package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.support.page.MultipageChecks;
import org.dustyroom.notes.support.page.PageFixture;
import org.dustyroom.notes.support.page.PageTestBase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MultipageNotebookTest extends PageTestBase {
    @Test
    void evictsEditedRastersAndSavesAllPagesInOrder() throws Exception {
        PageFixture pages = pages("multipage/edit");
        Notebook book = pages.getBook();
        Path file = pages.file("source");
        byte[] original = Files.readAllBytes(file);
        assertEquals(3, book.pageCount());
        book.select(1);
        pages.draw("middle");
        book.append();
        MultipageChecks.assertAppended(pages);
        Path staged = MultipageChecks.staged(book, 1, file);

        book.select(1);
        pages.assertPixel("marked");
        assertArrayEquals(original, Files.readAllBytes(file));
        assertThrows(IOException.class, () -> TiffWriter.save(book, pages.file("missing/out")));
        assertTrue(book.isModified());
        assertTrue(Files.exists(staged));
        TiffWriter.save(book, file);
        book.savedTo(file);
        assertFalse(Files.exists(staged));
        assertFalse(book.isModified());

        pages.reopen("source");
        MultipageChecks.assertSavedOrder(pages);
        Notebook saved = pages.getBook();
        saved.select(3);
        saved.append();
        assertEquals(62, saved.getPage().getWidth());
        saved.select(3);
        pages.assertPixel("clear");
    }

    @Test
    void failedLoadKeepsActiveInkAndCloseReleasesTemporaryPages() throws Exception {
        PageFixture pages = pages("multipage/edit");
        Notebook book = pages.getBook();
        pages.draw("first");
        book.select(1);
        MultipageChecks.assertOnlyActiveSheetLoaded(book, 1);
        Path staged = MultipageChecks.staged(book, 0, pages.file("source"));
        pages.discardFile("source");

        book.select(0);
        pages.assertPixel("first-marked");
        assertThrows(IOException.class, () -> book.select(1));
        MultipageChecks.assertOnlyActiveSheetLoaded(book, 0);
        pages.assertPixel("first-marked");
        assertTrue(book.isModified());
        pages.close();
        assertFalse(Files.exists(staged));
    }
}
