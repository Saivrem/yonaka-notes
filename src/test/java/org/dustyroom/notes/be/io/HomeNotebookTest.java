package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.nio.file.Path;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.be.persistence.RecentNotebook;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.home.HomeSteps;
import org.dustyroom.notes.support.home.Copies;
import org.dustyroom.notes.support.home.HiddenFile;
import org.dustyroom.notes.support.home.HomeTestBase;
import org.dustyroom.notes.support.notebook.RasterChecks;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HomeNotebookTest extends HomeTestBase {
    @Test
    void savingRefreshesTheLinkedCoverButKeepsTheIndependentCopy() throws Exception {
        HomeSteps home = getHome();
        Notebook book = createNotebook("home/small.json");
        Copies copies = home.saveAndRememberCopies(book, "first.tif", "duplicate.tif");
        home.indexLinkTo(copies.getOriginal());
        home.drawAndSave(copies.getOriginal(), book);

        home.reopenHistory();
        home.assertLinkedCovers(copies);
    }

    @Test
    void hiddenNotebookStaysHiddenAcrossScansUntilExplicitlyReopened() throws Exception {
        HomeSteps home = getHome();
        Notebook book = createNotebook("home/small.json");
        Path file = home.save(book, "night.tif");
        HiddenFile hidden = home.hideDiscoveredNotebook(3);

        home.reopenHistory();
        home.assertStillHidden(hidden);
        home.remember(file, book);
        home.assertScanned("reopened");
        home.hide(home.firstScanned());
        Notebook replacement = createNotebook("home/replacement.json");
        home.save(replacement, "night.tif");
        assertEquals(replacement.getId(), home.firstScanned().getId());
    }

    @Test
    void deletionKeepsSharedSettingsUntilTheLastKnownCopyIsRemoved() throws Exception {
        HomeSteps home = getHome();
        Notebook book = createNotebook("home/small.json");
        Copies copies = home.saveSharedCopies(book, "night.tif", "copy.tif");
        home.hideOldest();

        home.deleteNewest();
        home.assertCopies("one-copy", copies);

        home.remember(copies.getOriginal(), book);
        home.deleteNewest();
        home.assertCopies("deleted", copies);
        home.assertScanned("hidden");
    }

    @Test
    void staleCardCannotDeleteAReplacementFileOrItsSettings() throws Exception {
        HomeSteps home = getHome();
        Path file = home.save(createNotebook("home/small.json"), "night.tif");
        RecentNotebook stale = home.firstScanned();
        home.savePage(stale, 1);
        home.damage(file);

        assertThrows(IOException.class, () -> home.delete(stale));
        home.assertReplacementPreserved(stale, 1);
    }

    @Test
    void copiedNotebookRetainsMetadataAndPagesInAnEmptyProfile() throws Exception {
        HomeSteps home = getHome();
        Notebook book = createNotebook("home/portable.json");
        NotebookInfo info = home.info("indigo");
        home.markPages(book);
        Path original = home.saveWithMetadata(book, "original.tiff", info);

        Path copy = home.copy(original, "copy.tif");
        NotebookProfile fresh = newProfile("fresh");
        assertTrue(fresh.recent().entries().isEmpty());
        Notebook opened = openNotebook(copy, fresh);
        assertByExpected("home/copied-notebook.json", opened);

        NotebookDocuments.save(opened, copy, false);
        home.assertInfo(info, copy);
        home.assertSaveAsRetainsOriginal(opened, info, original);
    }

    @Test
    void editingForeignTiffPreservesSixteenBitSamplesAndRejectsStaleEdits() throws Exception {
        HomeSteps home = getHome();
        Path file = home.install("gray16.tif");
        NotebookInfo blank = home.info("empty-info");
        NotebookInfo updated = home.info("grayscale");
        home.assertInfo(blank, file);

        TiffInfoWriter.save(file, blank, updated);
        home.assertInfo(updated, file);
        RasterChecks.assertSamples(resources, "home/gray16.tif", file);
        home.assertRejectedEditPreservesFile(file, blank, updated);
    }

    @Test
    void homeHidesMissingPathsAndReadsMovedAndRestoredNotebooks() throws Exception {
        HomeSteps home = getHome();
        Notebook book = createNotebook("home/small.json");
        NotebookInfo info = home.info("forest");
        book.loadInfo(info);
        Copies copies = home.saveAndRememberCopies(book, "first.tif", "duplicate.tif");
        home.refresh(copies.getOriginal(), book);

        home.reopenHistory();
        home.assertRecent("duplicates", info);
        Path moved = home.move(copies.getOriginal(), "moved.tif");
        home.assertRecent("missing", info);

        Notebook reopened = openNotebook(moved);
        assertByExpected("home/forest.json", NotebookInfo.class, reopened.getInfo());
        home.remember(moved, reopened);
        home.assertRecent("moved", info);
        home.move(moved, "first.tif");
        home.assertRecent("duplicates", info);
    }
}
