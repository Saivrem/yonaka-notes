package org.dustyroom.notes.support.page;

import java.io.IOException;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;

public abstract class PaperHistoryTestBase extends PageTestBase {
    protected final PageFixture fittedImagePage() throws IOException {
        PageFixture pages = pages("adjust/copy");
        pages.fitImage("adjust/blue-12.png");
        return pages;
    }

    protected final PageFixture threeImagePages() throws IOException {
        PageFixture pages = pages("adjust/copy");
        pages.fitImage("adjust/red-4.png");
        pages.draw("dot");
        pages.append(1);
        pages.fitImage("adjust/blue-12.png");
        pages.adjust("shifted");
        pages.append(1);
        pages.fitImage("adjust/corners.png");
        pages.saveAndReopen("notebook", false);
        return pages;
    }

    protected final PageFixture editedGridPage() throws IOException {
        PageFixture pages = pages("adjust/undo");
        pages.getBook().applyPaper(Paper.GRID);
        pages.append(1);
        pages.fitImage("adjust/blue-8.png");
        pages.adjust("shifted");
        pages.saveAndReopen("notebook", false);
        pages.getBook().select(1);
        pages.draw("dot");
        return pages;
    }

    protected static void replaceSaveAndDeletePage(PageFixture pages) throws IOException {
        Notebook book = pages.getBook();
        book.setPaper(1, Paper.PLAIN);
        pages.save("notebook", false);
        book.deletePage(1);
    }

    protected static void undoDeletionAndPaperFromFirstPage(PageFixture pages) throws IOException {
        Notebook book = pages.getBook();
        book.undo();
        book.select(0);
        book.undo();
    }

    protected final PageFixture restoredImageWithSavePoint() throws IOException {
        PageFixture pages = editedGridPage();
        replaceSaveAndDeletePage(pages);
        undoDeletionAndPaperFromFirstPage(pages);
        pages.save("restored", true);
        return pages;
    }
}
