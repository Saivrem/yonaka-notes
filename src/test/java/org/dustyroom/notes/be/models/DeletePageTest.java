package org.dustyroom.notes.be.models;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.dustyroom.notes.support.notebook.RasterChecks;
import org.dustyroom.notes.support.page.DeletedPages;
import org.dustyroom.notes.support.page.PageFixture;
import org.dustyroom.notes.support.page.PageTestBase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.*;

class DeletePageTest extends PageTestBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/pages/delete/positions.csv", numLinesToSkip = 1)
    void restoresFirstMiddleAndLastWithTheirNeighbors(String position, int removed, int selected, int left, int right)
            throws Exception {
        PageFixture pages = pages("delete/three");
        Notebook book = pages.getBook();
        book.deletePage(removed);
        assertEquals(2, book.pageCount());
        assertEquals(selected, book.currentIndex());
        assertTrue(book.isModified());
        pages.save("without", true);
        DeletedPages.assertOrder(pages, left, right);

        book.undo();
        DeletedPages.assertRestoredAt(pages, removed);
        book.redo();
        assertFalse(book.isModified());
    }

    @Test
    void restoresUnsavedInkAndEditableImageAfterReplacingSource() throws Exception {
        PageFixture pages = pages("delete/restore");
        Notebook book = pages.getBook();
        DeletedPages.insertImageSheet(pages);
        pages.save("replace", true);
        book.select(1);
        pages.adjust("shifted");
        pages.draw("dot");
        int[] rendered = RasterChecks.pixels(book.readBackground(1));

        book.deletePage(1);
        pages.save("replace", false);
        pages.draw("dot");
        book.undo();
        assertEquals(2, book.pageCount());
        pages.assertPixel("clear");
        book.undo();
        DeletedPages.assertRestoredImage(pages, rendered);
        pages.redo(2);
        assertEquals(2, book.pageCount());
        pages.assertPixel("black");
    }

    @Test
    void releasesStagedInkWhenDeletionExpires() throws Exception {
        PageFixture pages = pages("delete/expire");
        Notebook book = pages.getBook();
        book.append();
        book.deletePage(0);
        book.undo();
        Path staged = book.storedPage(0).getFile();
        book.redo();

        pages.drawNumberedDots(4);
        assertTrue(Files.exists(staged));
        book.clearInk();
        DeletedPages.awaitReleased(staged);
    }

    @Test
    void keepsPageAndHistoryWhenSnapshotFails() throws Exception {
        PageFixture pages = pages("delete/three");
        Notebook book = pages.getBook();
        assertNull(book.cachedPage(2));
        Files.move(pages.file("source"), pages.file("moved"));

        assertThrows(IOException.class, () -> book.deletePage(2));
        pages.assertHistory("initial");
    }

    @Test
    void retainsFiveMixedStepsAndRejectsDeletingOnlySheet() throws Exception {
        PageFixture pages = pages("delete/mixed");
        Notebook book = pages.getBook();
        assertThrows(IllegalStateException.class, () -> book.deletePage(0));
        assertFalse(book.canUndo());

        pages.append(3);
        book.deletePage(0);
        book.deletePage(1);
        book.deletePage(0);
        pages.drawNumberedDots(3);
        assertEquals(5, pages.undoAll());
        pages.assertHistory("oldest");
    }
}
