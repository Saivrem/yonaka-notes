package org.dustyroom.notes.be.io;

import org.dustyroom.notes.be.models.ImagePlacement;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.support.page.PageFixture;
import org.dustyroom.notes.support.notebook.RasterChecks;
import org.dustyroom.notes.support.page.PaperHistoryTestBase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.dustyroom.notes.support.page.ImagePaperChecks.*;
import static org.junit.jupiter.api.Assertions.*;

class AdjustablePaperTest extends PaperHistoryTestBase {
    @ParameterizedTest(name = "Missing {0} on the destination sheet")
    @CsvFileSource(resources = "/pages/adjust/missing-layer.csv", numLinesToSkip = 1)
    void failedSelectionKeepsEditsOnBothSheetsForRetry(String layer) throws Exception {
        PageFixture pages = threeImagePages();
        Notebook book = pages.getBook();
        book.select(1);
        pages.draw("dot");
        book.select(0);
        book.clearInk();

        assertSelectionFailsWithoutLayer(pages, 1, layer);
        assertVisibleLayers(pages, 0, "blank");
        book.select(1);
        assertVisibleLayers(pages, 1, "ink");
        book.select(0);
        assertVisibleLayers(pages, 0, "blank");
    }

    @Test
    void interruptedSelectionKeepsTheActiveImageSheet() throws Exception {
        PageFixture pages = threeImagePages();

        assertInterruptedSelection(pages.getBook(), 1);
        assertVisibleLayers(pages, 0, "ink");
        pages.getBook().select(1);
        assertVisibleLayers(pages, 1, "blank");
    }

    @Test
    void cachesInkAndPaperOnlyForTheActiveSheetAcrossUndoAndRedo() throws Exception {
        PageFixture pages = threeImagePages();
        Notebook book = pages.getBook();
        assertOnlyCachedSheet(book, 0);
        book.select(1);
        assertOnlyCachedSheet(book, 1);
        pages.draw("dot");
        pages.save("marked", false);

        book.select(0);
        assertOnlyCachedSheet(book, 0);
        book.undo();
        assertOnlyCachedSheet(book, 1);
        pages.assertPixel("blank");
        book.select(2);
        assertOnlyCachedSheet(book, 2);
        book.redo();
        assertOnlyCachedSheet(book, 1);
        pages.assertPixel("ink");

        pages.saveAndReopen("restored", false);
        assertLayersMatch(pages, "marked");
        assertOnlyCachedSheet(pages.getBook(), 0);
    }

    @Test
    void undoRestoresReplacedImageAfterSaveAndPageDeletion() throws Exception {
        PageFixture pages = editedGridPage();
        int[] paper = rendered(pages);
        replaceSaveAndDeletePage(pages);

        undoDeletionAndPaperFromFirstPage(pages);
        assertRestored(pages, paper);
    }

    @Test
    void editingPaperAfterRedoBranchesTheRestoredSavePoint() throws Exception {
        PageFixture pages = restoredImageWithSavePoint();
        Notebook book = pages.getBook();
        book.undo();
        pages.assertPixel("blank");
        book.redo();
        assertFalse(book.isModified());
        book.redo();
        assertEquals(Paper.PLAIN, book.paper(1));
        assertTrue(book.isModified());
        book.setPaper(1, Paper.PLAIN);
        assertTrue(book.canRedo());
        book.setPaper(1, Paper.DOTS);
        assertFalse(book.canRedo());
    }

    @Test
    void savedRestoredPaperCanReopenWithoutTheSource() throws Exception {
        PageFixture pages = restoredImageWithSavePoint();
        pages.discardFile("notebook");
        pages.reopen("restored");
        pages.getBook().select(1);
        assertPlacement(pages, "shifted");
        assertOriginal(pages, "blue-8");
        pages.assertPixel("ink");
        assertFalse(pages.getBook().canUndo());
    }

    @Test
    void redoRestoresAReplacementImage() throws Exception {
        PageFixture pages = pages("adjust/replacement");
        pages.fitImage("adjust/red-3.png");
        pages.fitImage("adjust/blue-5.png");
        pages.adjust("shifted");
        pages.save("replacement", false);

        pages.getBook().undo();
        assertOriginal(pages, "red-3");
        pages.getBook().redo();
        assertOriginal(pages, "blue-5");
        assertPlacement(pages, "shifted");
        assertFalse(pages.getBook().isModified());
    }

    @Test
    void copiedImagePaperRemainsIndependentAfterEvictionAndReopening() throws Exception {
        PageFixture pages = pages("adjust/copy");
        pages.fitImage("adjust/blue-12.png");
        pages.adjust("shifted");
        pages.draw("dot");
        int[] paper = rendered(pages);
        Notebook book = pages.getBook();
        book.appendWithSamePaper();
        assertOnlyCachedSheet(book, 1);
        assertPlacement(pages, "shifted");
        pages.assertPixel("blank");
        assertArrayEquals(paper, rendered(pages));

        book.select(0);
        assertOnlyCachedSheet(book, 0);
        pages.assertPixel("ink");
        pages.fitImage("adjust/red-4.png");
        pages.append(2);
        pages.saveAndReopen("practice", false);
        Notebook reopened = pages.getBook();
        reopened.select(1);
        assertPlacement(pages, "shifted");
        assertOriginal(pages, "blue-12");
        RasterChecks.assertJpegPaper(paper, reopened.readBackground(1));

        reopened.adjustImage(reopened.readOriginal(1), ImagePlacement.FIT);
        reopened.select(0);
        pages.assertPixel("ink");
        assertOriginal(pages, "red-4");
    }

    @Test
    void copiesLegacyPlacementAtTheSameLogicalOffset() throws Exception {
        PageFixture pages = pages("adjust/legacy");
        pages.fitImage("adjust/blue-15.png");
        pages.adjust("initial");
        Notebook book = pages.getBook();
        book.appendWithSamePaper();
        assertEquals(30, book.getPage().getWidth());
        assertEquals(18, book.getPage().getHeight());
        assertPlacement(pages, "doubled");
    }

    @Test
    void restoresOriginalPixelsPlacementAndInkAfterEvictionAndSaveAs() throws Exception {
        PageFixture pages = pages("adjust/save-as");
        pages.fitImage("adjust/corners.png");
        pages.draw("dot");
        pages.adjust("hidden");
        pages.append(2);
        assertNull(pages.getBook().cachedPage(0));
        pages.save("exercise", false);
        pages.save("copy", true);
        pages.discardFile("exercise");
        assertComposite(pages, "copy", "ink");
        assertComposite(pages, "copy", "paper");

        pages.reopen("copy");
        Notebook book = pages.getBook();
        assertEquals(3, book.pageCount());
        assertPlacement(pages, "hidden");
        assertOriginal(pages, "corners");
        pages.adjust("visible");
        pages.assertPixel("red", book.cachedBackground(0));
        pages.assertPixel("ink");
        pages.save("copy", false);
        assertComposite(pages, "copy", "jpegRed");

        book.setPaper(0, Paper.GRID);
        pages.save("copy", false);
        assertEquals(0, TiffLayers.read(pages.file("copy")).getFirst().getOriginal());
    }

    @Test
    void storesTransparentIndexedSourceWithoutFlatteningIt() throws Exception {
        PageFixture pages = pages("adjust/indexed");
        pages.fitImage("adjust/indexed.png");
        pages.saveAndReopen("palette", false);
        assertOriginal(pages, "indexed");
    }

    @Test
    void movesAndFadesImageOnNewImagePage() throws Exception {
        PageFixture pages = pages("adjust/fade");
        pages.getBook().appendImage(PageFixture.PAGES.image("adjust/blue-15.png"));
        pages.adjust("faded");
        pages.saveAndReopen("page", false);

        Notebook book = pages.getBook();
        book.select(1);
        assertPlacement(pages, "faded");
        pages.assertJpegPixel("outside", book.cachedBackground(1), 30);
        assertFadedBlue(book.cachedBackground(1));
        book.adjustImage(book.readOriginal(1), ImagePlacement.FIT);
        pages.assertPixel("fitted", book.cachedBackground(1));
    }
}
