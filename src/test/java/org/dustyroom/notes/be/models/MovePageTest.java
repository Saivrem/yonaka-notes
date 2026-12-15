package org.dustyroom.notes.be.models;

import java.awt.image.BufferedImage;
import java.util.List;
import org.dustyroom.notes.support.page.HistoryTestBase;
import org.dustyroom.notes.support.page.PageFixture;
import org.dustyroom.notes.support.page.PageOrderChecks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.*;

class MovePageTest extends HistoryTestBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/pages/order/positions.csv", numLinesToSkip = 1)
    void keepsTheSameSheetOpenAndMapsEveryPosition(String name, int from, int to, int active,
                                                  int first, int middle, int last) throws Exception {
        PageFixture pages = pages("multipage/edit");
        Notebook book = pages.getBook();
        book.select(active);
        BufferedImage open = book.getPage();

        PageMove move = book.movePage(from, to);

        assertEquals(new PageMove(from, to), move);
        assertSame(open, book.getPage());
        PageOrderChecks.assertMoved(pages, move, active, List.of(first, middle, last));
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/pages/order/invalid.csv", numLinesToSkip = 1)
    void rejectsInvalidPositionsBeforeChangingTheNotebook(String name, int from, int to) throws Exception {
        PageFixture pages = pages("delete/three");

        assertThrows(IndexOutOfBoundsException.class, () -> pages.getBook().movePage(from, to));

        pages.assertHistory("initial");
    }

    @Test
    void returningTheOnlySheetToItsPositionPreservesRedo() throws Exception {
        PageFixture pages = pages("history/empty");
        pages.draw("dot");
        pages.undo();

        assertNull(pages.getBook().movePage(0, 0));

        pages.assertHistory("undone");
    }

    @Test
    void movesShareHistoryWithStrokesAndDeletions() throws Exception {
        history("page-order")
                .then(pages -> pages.draw("dot"))
                .then(pages -> pages.getBook().movePage(2, 0))
                .then(pages -> pages.getBook().deletePage(1))
                .thenAssert(checkpoint("removed"))
                .then(PageFixture::undo)
                .thenAssert(checkpoint("restored"))
                .then(PageFixture::undo)
                .thenAssert(checkpoint("moved-back"))
                .then(PageFixture::undo)
                .thenAssert(checkpoint("original"))
                .then(pages -> pages.redo(3))
                .thenAssert(checkpoint("removed"))
                .execute();
    }

    @Test
    void returningToSavedOrderThroughAnotherMoveClearsModified() throws Exception {
        Notebook book = pages("multipage/edit").getBook();
        book.movePage(2, 0);
        book.movePage(0, 2);

        assertFalse(book.isModified());
        assertTrue(book.canUndo());
    }

    @Test
    void droppingTheOldestMoveFromHistoryKeepsItsSheetReadable() throws Exception {
        PageFixture pages = pages("multipage/edit");
        pages.getBook().select(1);
        PageOrderChecks.moveFirstToLast(pages, 6);

        assertEquals(5, pages.undoAll());
        assertEquals(0, pages.getBook().currentIndex());
        pages.assertImage("multipage/page-0.png", pages.getBook().readPage(2));
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/pages/order/save.csv", numLinesToSkip = 1)
    void savesEachSheetWithItsOwnLayersAndPrintResolution(String name, String destination, boolean saveAs)
            throws Exception {
        PageFixture pages = pages("order/layers");
        PageOrderChecks.prepareLayeredNotebook(pages);

        pages.getBook().movePage(2, 0);
        pages.saveAndReopen(destination, saveAs);

        PageOrderChecks.assertSaved(pages, saveAs);
    }
}
