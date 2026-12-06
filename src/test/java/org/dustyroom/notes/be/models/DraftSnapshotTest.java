package org.dustyroom.notes.be.models;

import org.dustyroom.notes.support.page.DeletedPages;
import org.dustyroom.notes.support.page.PageFixture;
import org.dustyroom.notes.support.page.PageTestBase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DraftSnapshotTest extends PageTestBase {
    @Test
    void preservesInkAndImageSourcesAfterTheLiveNotebookChangesAndCloses() throws Exception {
        PageFixture pages = pages("delete/restore");
        DeletedPages.insertImageSheet(pages);
        Notebook live = pages.getBook();
        live.select(1);
        pages.draw("dot");

        try (Notebook snapshot = live.snapshot()) {
            live.clearInk();
            live.deletePage(1);
            pages.close();

            assertEquals(3, snapshot.pageCount());
            pages.assertPixel("black", snapshot.readPage(1));
            pages.assertImage("delete/guide.png", snapshot.readOriginal(1));
            pages.assertPixel("clear", snapshot.readPage(0));
        }
    }
}
