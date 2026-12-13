package org.dustyroom.notes.be.io;

import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.support.page.PageFixture;
import org.dustyroom.notes.support.page.PaperHistoryTestBase;
import org.junit.jupiter.api.Test;

class JpegPaperTest extends PaperHistoryTestBase {
    @Test
    void aCopiedSheetKeepsItsOriginalTilesWhenTheFirstSheetChanges() throws Exception {
        PageFixture pages = fittedImagePage();
        StoredPaperChecks paper = StoredPaperChecks.saveOriginal(pages);
        Notebook book = pages.getBook();

        book.appendWithSamePaper();
        book.select(0);
        pages.adjust("shifted");
        paper.saveAndReopen();

        paper.assertAdjusted(0);
        paper.assertUnchanged(1);
    }

    @Test
    void inkEditsReuseTheEncodedPaperAcrossReopeningAndReplacement() throws Exception {
        PageFixture pages = fittedImagePage();
        StoredPaperChecks paper = StoredPaperChecks.saveOriginal(pages);

        pages.draw("dot");
        paper.saveAndReopen();
        paper.assertUnchanged(0);

        pages.adjust("shifted");
        paper.saveAndReopen();
        paper.assertAdjusted(0);
    }

    @Test
    void undoRetainsTheEncodedPaperAfterSavingOverTheDeletedPage() throws Exception {
        PageFixture pages = fittedImagePage();
        pages.append(1);
        StoredPaperChecks paper = StoredPaperChecks.saveOriginal(pages);

        pages.getBook().deletePage(0);
        paper.saveAndAssertReleased();
        paper.assertUndoRestoresImage();
    }

    @Test
    void undoKeepsTheOriginalAndTilesAfterReplacingAnImageWithATemplate() throws Exception {
        PageFixture pages = fittedImagePage();
        StoredPaperChecks paper = StoredPaperChecks.saveOriginal(pages);

        pages.getBook().setPaper(0, Paper.GRID);
        paper.saveAndAssertReleased();
        paper.assertUndoRestoresImage();
    }
}
