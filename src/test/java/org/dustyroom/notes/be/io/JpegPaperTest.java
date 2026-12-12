package org.dustyroom.notes.be.io;

import java.util.List;
import org.dustyroom.notes.support.page.PageFixture;
import org.dustyroom.notes.support.page.PageTestBase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class JpegPaperTest extends PageTestBase {
    @Test
    void aCopiedSheetKeepsItsOriginalTilesWhenTheFirstSheetChanges() throws Exception {
        PageFixture pages = pages("adjust/copy");
        pages.fitImage("adjust/blue-12.png");
        pages.saveAndReopen("document", false);
        List<String> first = StoredPaperChecks.tiles(pages.file("document"));

        pages.getBook().appendWithSamePaper();
        pages.getBook().select(0);
        pages.adjust("shifted");
        pages.saveAndReopen("document", false);

        assertNotEquals(first, StoredPaperChecks.tiles(pages.file("document")));
        assertEquals(first, StoredPaperChecks.tiles(pages.file("document"), 1));
        pages.assertImage("adjust/blue-12.png", pages.getBook().readOriginal(1));
    }

    @Test
    void inkEditsReuseTheEncodedPaperAcrossReopeningAndReplacement() throws Exception {
        PageFixture pages = pages("adjust/copy");
        pages.fitImage("adjust/blue-12.png");
        pages.saveAndReopen("document", false);
        List<String> first = StoredPaperChecks.tiles(pages.file("document"));

        pages.draw("dot");
        pages.saveAndReopen("document", false);
        assertEquals(first, StoredPaperChecks.tiles(pages.file("document")));

        pages.adjust("shifted");
        pages.saveAndReopen("document", false);
        assertNotEquals(first, StoredPaperChecks.tiles(pages.file("document")));
        pages.assertImage("adjust/blue-12.png", pages.getBook().readOriginal(0));
    }

    @Test
    void undoRetainsTheEncodedPaperAfterSavingOverTheDeletedPage() throws Exception {
        PageFixture pages = pages("adjust/copy");
        pages.fitImage("adjust/blue-12.png");
        pages.append(1);
        pages.saveAndReopen("document", false);
        List<String> first = StoredPaperChecks.tiles(pages.file("document"));

        pages.getBook().deletePage(0);
        pages.save("document", false);
        pages.undo();
        pages.saveAndReopen("document", false);

        assertEquals(first, StoredPaperChecks.tiles(pages.file("document")));
        pages.assertImage("adjust/blue-12.png", pages.getBook().readOriginal(0));
    }
}
