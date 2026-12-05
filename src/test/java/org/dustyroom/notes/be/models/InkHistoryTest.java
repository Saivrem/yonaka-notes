package org.dustyroom.notes.be.models;

import org.dustyroom.notes.support.page.PageFixture;
import org.dustyroom.notes.support.page.HistoryTestBase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.*;

class InkHistoryTest extends HistoryTestBase {
    @Test
    void historyFollowsTimeAcrossPagesSaveAndEviction() throws Exception {
        history("chronology")
                .then(markAndAdvance("dot", 2))
                .thenAssert(evicted(0))
                .then(pages -> pages.save("three", true))
                .thenAssert(checkpoint("saved"))
                .then(undoFromPage(0))
                .thenAssert(checkpoint("undone"))
                .then(PageFixture::redo)
                .thenAssert(checkpoint("redone"))
                .then(PageFixture::undo)
                .then(undoFromPage(1))
                .then(pages -> pages.draw("branch"))
                .thenAssert(checkpoint("branched"))
                .then(pages -> pages.getBook().select(0))
                .thenAssert(checkpoint("first-page"))
                .execute();
    }

    @Test
    void undoRestoresNativeGraySamplesAndInheritedPaper() throws Exception {
        PageFixture pages = pages("history/gray");
        Notebook book = pages.getBook();
        pages.draw("dot");
        pages.erase("dot");
        book.undo();
        pages.assertPixel("opaque");
        book.undo();
        pages.assertPixel("original");
        pages.assertHistory("restored");

        book.setPaper(0, Paper.DOTS);
        pages.assertHistory("new-paper");
        book.undo();
        assertEquals(Paper.PLAIN, book.paper(0));
        pages.assertHistory("restored");
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/pages/history/clear.csv", numLinesToSkip = 1)
    void undoRestoresTheOriginalPageAndHistoryAfterClear(String caseName, String fixture) throws Exception {
        history(fixture)
                .then(pages -> pages.getBook().clearInk())
                .thenAssert(pages -> pages.assertPixel("clear"))
                .then(PageFixture::undo)
                .thenAssert(checkpoint("restored"))
                .execute();
    }

    @Test
    void trimmingKeepsRecentStepsAndDoesNotMistakeAnEvictedRevisionForTheSavePoint() throws Exception {
        PageFixture pages = pages("history/trimming");
        pages.repeatStrokeAndErase("line", "eraser", 36);
        assertEquals(5, pages.undoAll());
        pages.assertHistory("trimmed");
        pages.redo(5);
        pages.assertHistory("redone");
    }

    @Test
    void erasingEmptyInkPreservesRedo() throws Exception {
        PageFixture pages = pages("history/empty");
        pages.draw("dot");
        pages.getBook().undo();
        pages.erase("dot");
        pages.assertHistory("undone");
    }
}
