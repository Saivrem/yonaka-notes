package org.dustyroom.notes.support.page;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.PageMove;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.SheetSize;
import org.dustyroom.notes.support.notebook.RasterChecks;

import static org.junit.jupiter.api.Assertions.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class PageOrderChecks {
    public static void moveFirstToLast(PageFixture pages, int times) {
        Notebook book = pages.getBook();
        for (int index = 0; index < times; index++) {
            book.movePage(0, book.pageCount() - 1);
        }
    }

    public static void assertMoved(PageFixture pages, PageMove move, int active, List<Integer> order) throws IOException {
        Notebook book = pages.getBook();
        assertEquals(order.size(), book.pageCount());
        assertTrue(book.isModified());
        assertTrue(book.canUndo());
        assertFalse(book.canRedo());
        MultipageChecks.assertOnlyActiveSheetLoaded(book, order.indexOf(active));
        for (int index = 0; index < order.size(); index++) {
            int source = order.get(index);
            assertEquals(index, move.newIndex(source), "new position of page " + source);
            pages.assertImage("multipage/page-" + source + ".png", book.readPage(index));
        }
    }

    public static void prepareLayeredNotebook(PageFixture pages) throws IOException {
        Notebook book = pages.getBook();
        List<SheetSize> sizes = PageFixture.PAGES.jsonList("order/sizes.json", SheetSize.class);
        book.setPaper(0, Paper.GRID);
        pages.draw("first");
        book.append(sizes.getFirst());
        book.setPaper(1, Paper.RULED);
        pages.draw("second");
        book.append(sizes.getLast());
        book.fitImagePaper(PageFixture.PAGES.image("delete/guide.png"), "Guide");
        pages.adjust("shifted");
        pages.draw("third");
        pages.saveAndReopen("source", false);
        Files.copy(pages.file("source"), pages.file("original"));
    }

    public static void assertSaved(PageFixture pages, boolean saveAs) throws IOException {
        Notebook actual = pages.getBook();
        assertFalse(actual.isModified());
        if (saveAs) {
            assertEquals(-1L, Files.mismatch(pages.file("original"), pages.file("source")));
        }
        try (Notebook original = TiffReader.open(pages.file("original"))) {
            if (saveAs) {
                assertNotEquals(original.getId(), actual.getId());
            } else {
                assertEquals(original.getId(), actual.getId());
            }
            assertEquals(original.pageCount(), actual.pageCount());
            assertSheet(original, 2, actual, 0);
            assertSheet(original, 0, actual, 1);
            assertSheet(original, 1, actual, 2);
        }
    }

    private static void assertSheet(Notebook original, int from, Notebook actual, int to) throws IOException {
        String sheet = "page " + from + " moved to " + to;
        assertEquals(original.density(from), actual.density(to), sheet);
        assertEquals(original.resolution(from), actual.resolution(to), sheet);
        assertEquals(original.paper(from), actual.paper(to), sheet);
        assertEquals(original.paperName(from), actual.paperName(to), sheet);
        assertEquals(original.placement(from), actual.placement(to), sheet);
        RasterChecks.assertPixels(original.readPage(from), actual.readPage(to), sheet + " ink");
        RasterChecks.assertPixels(original.readBackground(from), actual.readBackground(to), sheet + " paper");
        if (original.paper(from) == Paper.IMAGE) {
            RasterChecks.assertPixels(original.readOriginal(from), actual.readOriginal(to), sheet + " original");
        }
    }
}
