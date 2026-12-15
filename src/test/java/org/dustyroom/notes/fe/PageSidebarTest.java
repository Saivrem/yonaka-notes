package org.dustyroom.notes.fe;

import java.util.UUID;
import javax.swing.Icon;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.support.editor.Edt;
import org.dustyroom.notes.support.scenario.Scenario;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

@Isolated("Switches paper colors to verify thumbnail contrast")
class PageSidebarTest extends FileWorkflowBase {
    @Test
    void quitReleasesTheTiffEvenWhenANeighboringPreviewHasNotStarted() throws Exception {
        sidebar().openSavedPair();
        sidebar().quitBeforeThumbnailStarts();
    }

    @Test
    void failedQuitAllowsReplacementPreviewsBeforeTheRetiredWorkerRuns() throws Exception {
        sidebar().openSavedPair();
        sidebar().resumePreviewsAfterFailedQuit();
    }

    @Test
    void restoredPageAndSelectionAreReadyBeforeFirstPaintStartsTheThumbnails() throws Exception {
        SidebarSteps pages = sidebar();
        pages.openSavedPair();
        editor().open();
        pages.assertView("savedPosition");
        pages.assertFirstPaintStartsThumbnailLoading();
        pages.assertView("reopened");
    }

    @Test
    void selectingASheetWithAReadyThumbnailReusesItsPreview() throws Exception {
        SidebarSteps pages = sidebar();
        pages.openSavedPair();
        Icon first = pages.readyFirstThumbnail();
        pages.clickThumbnail(0);
        pages.assertFirstThumbnailReused(first);
    }

    @Test
    void movingTheLastThumbnailPreservesTheOpenSheetThroughHistoryAndSave() throws Exception {
        Scenario.start(this::sidebar)
                .then(SidebarSteps::openSavedTrio)
                .thenAssert(pages -> pages.assertView("middleOfThree"))
                .then(SidebarSteps::moveLastToFront)
                .thenAssert(pages -> pages.assertView("lastMovedFirst"))
                .then(SidebarSteps::undoMove)
                .thenAssert(pages -> pages.assertView("middleOfThree"))
                .then(SidebarSteps::redoMove)
                .thenAssert(pages -> pages.assertView("lastMovedFirst"))
                .then(SidebarSteps::saveAndReopen)
                .thenAssert(pages -> pages.assertView("reopenedInNewOrder"))
                .execute();
    }

    @Test
    void scrollingUnderAStationaryPointerKeepsTheInsertionLineAtTheDropPosition() throws Exception {
        SidebarSteps pages = sidebar();
        pages.openSavedTrio();
        pages.scrollToTopDuringDrag();
        pages.assertView("lastMovedFirst");
    }

    @Test
    void movingTheFirstThumbnailToTheEndIgnoresPreviewsFromThePreviousOrder() throws Exception {
        SidebarSteps pages = sidebar();
        pages.openSavedTrio();
        pages.moveFirstToEndWhileLoading();
        pages.assertView("firstMovedLast");
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/sidebar/cancel-drag.csv", numLinesToSkip = 1)
    void cancelledOrUnchangedDragPreservesSelectionOrderAndHistory(String scenario, int row, boolean below,
                                                                  String release) throws Exception {
        SidebarSteps pages = sidebar();
        pages.openSavedTrio();
        pages.dragLastOver(row, below, release);
        pages.assertUnchangedTrio();
    }

    @Test
    void firstStrokeDuringThumbnailLoadingAppearsInTheSidebar() throws Exception {
        SidebarSteps pages = sidebar();
        pages.openBlankNotebook();
        pages.drawWhileLoading();
        pages.assertLeftMarkOnly();
    }

    @Test
    void undoDuringThumbnailLoadingRemovesOnlyTheLatestStroke() throws Exception {
        SidebarSteps pages = sidebar();
        pages.openBlankNotebook();
        pages.mark(21);
        pages.mark(63);
        pages.undoWhileLoading();
        pages.assertLeftMarkOnly();
    }

    @Test
    void selectingAnotherSheetDuringThumbnailLoadingKeepsEachPreviewWithItsSheet() throws Exception {
        SidebarSteps pages = sidebar();
        pages.openSavedPair();
        editor().open();
        pages.selectFirstSheetWhileLoading();
        pages.assertView("firstSheet");
    }

    @Test
    void replacingTheNotebookDuringThumbnailLoadingShowsTheNewBlankSheet() throws Exception {
        SidebarSteps pages = sidebar();
        pages.openBlankNotebook();
        pages.mark(21);
        pages.createNotebookWhileLoading();
        pages.assertNewNotebookThumbnail();
    }

    @Test
    void changingPaperDuringThumbnailLoadingShowsTheNewGrid() throws Exception {
        SidebarSteps pages = sidebar();
        pages.openBlankNotebook();
        pages.changePaperWhileLoading();
        pages.assertChangedPaperThumbnail();
    }

    @Test
    void thinLineSurvivesReductionOnTheActiveAndAnUncachedTiffPage() throws Exception {
        sidebar().launch();
        sidebar().drawThinLineAndSave();
        sidebar().assertUncachedThinLine();
    }

    @Test
    void appendedSheetKeepsItsNumberAndInkAfterSavingAndReopening() throws Exception {
        SidebarSteps pages = sidebar();
        FileSession editor = editor();
        pages.openBlankNotebook();
        pages.assertView("onePage");
        pages.mark(21);
        pages.append();
        pages.assertView("appended");
        pages.mark(63);
        pages.assertMarkedPreview();
        pages.select(0);
        pages.assertView("firstSheet");
        pages.select(1);
        pages.assertView("secondSheet");
        editor.save();
        pages.select(0);
        editor.open();
        pages.assertView("reopened");
    }

    @Test
    void cancelledAndFailedSaveAsKeepTheLastSavedPosition() throws Exception {
        SidebarSteps pages = sidebar();
        FileSession editor = editor();
        pages.openSavedPair();
        pages.select(0);
        editor.chooseDestination(null);
        Edt.run(() -> editor.clickFile(3, "Save As…"));
        editor.chooseDestination("missing/failed.tif");
        editor.saveAs();
        editor.assertErrorContains("failed.tif");
        editor.open();
        pages.assertView("savedPosition");

    }

    @Test
    void copiedAndRenamedNotebooksKeepIndependentPositions() throws Exception {
        SidebarSteps pages = sidebar();
        FileSession editor = editor();
        pages.openSavedPair();
        editor.chooseDestination("copy.tif");
        editor.saveAs();
        UUID original = pages.assertCopyIdentity("two-sheets.tif", "copy.tif");
        pages.open("copy.tif");
        pages.assertView("savedPosition");
        pages.select(0);
        editor.save();
        pages.renameAndOpen("two-sheets.tif", "renamed.tif");
        pages.assertView("savedPosition");
        pages.open("copy.tif");
        pages.assertView("copyPosition");
        pages.shorten("renamed.tif", original);
        pages.open("renamed.tif");
        pages.assertView("onePage");
    }

    @Test
    void trashTargetsItsThumbnailAndMenuTargetsTheActiveSheet() throws Exception {
        SidebarSteps pages = sidebar();
        pages.launch();
        pages.assertDeleteEnabled(false);
        pages.paper(Paper.DOTS);
        pages.append();
        pages.paper(Paper.GRID);
        pages.append();
        pages.assertSelected(2);

        pages.deleteThumbnail(0);
        pages.assertSelected(0);
        pages.assertPapers("deletedFirst");
        pages.deleteActive();
        pages.attemptLastDeletion();
        pages.assertPapers("last");
        pages.assertDeleteEnabled(false);
        pages.undo();
        pages.assertPapers("restoredSecond");
        pages.assertDeleteEnabled(true);
        pages.undo();
        pages.assertSelected(0);
        pages.assertPapers("restoredFirst");
    }

    @Test
    void applyButtonChangesExistingAndFutureSheetsWhileAllowingIndividualOverrides() throws Exception {
        SidebarSteps pages = sidebar();
        pages.launch();
        pages.append();
        pages.paper(Paper.GRID);
        pages.applyNotebookPaper();
        pages.paper(Paper.PLAIN);
        pages.append();
        pages.assertPapers("notebook");
    }

    @Test
    void imagePageKeepsOriginalPixelsAndHalfUnitDimensions() throws Exception {
        SidebarSteps pages = sidebar();
        pages.launch();
        pages.cancelImage();
        pages.rejectDamagedImage();
        pages.appendStamp();
        pages.assertHalfUnitPage();
        pages.append();
        pages.saveWithoutSource();
        pages.assertReopenedStamp();
    }

    @Test
    void appendsCurrentPaperOverrideAndKeepsTheNotebookDefault() throws Exception {
        SidebarSteps pages = sidebar();
        pages.launch();
        pages.paper(Paper.DOTS);
        pages.appendInherited();
        pages.paper(Paper.GRID);
        pages.append();
        pages.assertPapers("overrides");
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/sidebar/print-sizes.csv", numLinesToSkip = 1)
    void sizedSheetBecomesActiveAndPlusInheritsItsPrintSize(String label, double width, double height, int dpi,
                                                            int pixelsWide, int pixelsHigh) throws Exception {
        sidebar().launch();
        sidebar().cancelSizedPage();
        sidebar().appendSizedPage(width, height, dpi);
        sidebar().append();
        sidebar().assertInheritedPrintSize(dpi, pixelsWide, pixelsHigh);
    }
}
