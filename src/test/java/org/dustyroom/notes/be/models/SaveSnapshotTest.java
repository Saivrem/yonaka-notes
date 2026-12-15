package org.dustyroom.notes.be.models;

import java.nio.file.Files;
import java.nio.file.Path;
import org.dustyroom.notes.support.page.MultipageChecks;
import org.dustyroom.notes.support.page.PageFixture;
import org.dustyroom.notes.support.page.PageTestBase;
import org.dustyroom.notes.support.page.SaveRevisions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SaveSnapshotTest extends PageTestBase {
    @Test
    void publishingAnOlderOrderLeavesTheMoveUnsavedUntilUndone() throws Exception {
        PageFixture pages = pages("multipage/edit");
        SaveRevisions saves = revisions(pages);
        Notebook book = pages.getBook();
        saves.capture("first");
        book.movePage(2, 0);

        saves.publish(0);
        saves.assertOnDisk(0);
        assertTrue(book.isModified());
        assertFalse(saves.matches(0));
        pages.assertPixel("first-marked", book.readPage(1));

        assertEquals(new PageMove(0, 2), book.replayPageMove(false));
        assertTrue(saves.matches(0));
        assertFalse(book.isModified());
        assertEquals(new PageMove(2, 0), book.replayPageMove(true));
        assertTrue(book.isModified());
    }

    @Test
    void snapshotMatchesOnlyTheSessionThatCreatedIt() throws Exception {
        PageFixture pages = pages("multipage/edit");
        try (Notebook snapshot = pages.getBook().snapshot()) {
            assertTrue(pages.getBook().matchesSnapshot(snapshot));

            pages.reopen("source");
            assertFalse(pages.getBook().matchesSnapshot(snapshot));
        }
    }

    @Test
    void writesBothCapturedInkRevisionsAfterTheirSourcePathIsReplaced() throws Exception {
        PageFixture pages = pages("multipage/edit");
        SaveRevisions saves = revisions(pages);
        saves.capture("first");
        saves.capture("middle");

        saves.publish(0);
        saves.assertOnDisk(0);
        saves.assertOffsetsMoved();
        saves.assertOriginalAvailable();
        assertTrue(saves.matches(1));

        saves.publish(1);
        saves.assertOnDisk(1);
        saves.assertOriginalReleased();
        assertFalse(pages.getBook().isModified());
    }

    @Test
    void queuedSaveKeepsEvictedInkUntilTheLastReaderFinishes() throws Exception {
        PageFixture pages = pages("multipage/edit");
        SaveRevisions saves = revisions(pages);
        Notebook book = pages.getBook();
        saves.capture("first");
        book.select(1);
        Path staged = MultipageChecks.staged(book, 0, pages.file("source"));
        saves.capture("middle");

        saves.publish(0);
        saves.assertOnDisk(0);
        MultipageChecks.assertOnlyActiveSheetLoaded(book, 1);
        pages.close();
        assertTrue(Files.exists(staged));

        saves.publishDetached(1);
        saves.assertOnDisk(1);
        assertFalse(Files.exists(staged));
    }

    @Test
    void releasesThePreviousPaperSourceWhileLaterInkIsStillUnsaved() throws Exception {
        PageFixture pages = pages("multipage/edit");
        pages.saveAndReopen("source", false);
        SaveRevisions saves = revisions(pages);
        saves.capture("first");
        pages.draw("middle");

        saves.publish(0);
        saves.assertOriginalReleased();
        saves.assertOnDisk(0);
        assertTrue(pages.getBook().isModified());
        pages.assertPixel("marked");
    }

    @Test
    void aSaveFinishingAfterDeletionLeavesUndoIndependentOfBothTiffVersions() throws Exception {
        PageFixture pages = pages("multipage/edit");
        pages.save("source", false);
        Notebook book = pages.getBook();
        SaveRevisions saves = revisions(pages);
        saves.capture("first");
        book.deletePage(0);

        saves.publish(0);
        saves.assertOriginalReleased();
        StoredPage published = book.storedPage(0);
        saves.close();
        pages.save("source", false);
        MultipageChecks.assertReleased(published);

        book.undo();
        pages.assertPixel("first-marked");
        assertTrue(book.isModified());
        book.redo();
        assertFalse(book.isModified());
    }

    @Test
    void retainsBothRevisionsForRetryAfterAWriteFailure() throws Exception {
        SaveRevisions saves = revisions(pages("multipage/edit"));
        saves.capture("first");
        saves.capture("middle");

        saves.failAndKeepOriginal(0);
        saves.publish(0);
        saves.assertOnDisk(0);
        saves.publish(1);
        saves.assertOnDisk(1);
    }

    @Test
    void savesQueuedRevisionsAfterTheEditorReleasesTheNotebook() throws Exception {
        PageFixture pages = pages("multipage/edit");
        SaveRevisions saves = revisions(pages);
        saves.capture("first");
        saves.capture("middle");
        pages.close();

        saves.publishDetached(0);
        saves.assertOriginalAvailable();
        saves.assertOnDisk(0);
        saves.publishDetached(1);
        saves.assertOnDisk(1);
        saves.assertOriginalReleased();
    }

    @Test
    void preservesLaterSheetAndPaperEditsAndRecognizesUndoBackToTheSavedState() throws Exception {
        PageFixture pages = pages("multipage/edit");
        SaveRevisions saves = revisions(pages);
        Notebook book = pages.getBook();
        saves.capture("first");
        book.deletePage(0);
        book.setPaper(0, Paper.RULED);

        saves.publish(0);
        assertEquals(2, book.pageCount());
        assertEquals(Paper.RULED, book.paper(0));
        assertTrue(book.isModified());
        assertFalse(saves.matches(0));
        book.undo();
        book.undo();
        assertTrue(saves.matches(0));
        assertFalse(book.isModified());
        pages.assertPixel("first-marked", book.readPage(0));
    }
}
