package org.dustyroom.notes.fe;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.*;

class NotebookWindowTest extends FileWorkflowBase {
    @Test
    void aboutIncludesTheAuthorLicenseAndBuildVersion() throws Exception {
        WindowSteps.assertAbout(NotebookWindow.aboutText());
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/files/launchers.csv", numLinesToSkip = 1)
    void onlyTheMacAppLauncherUsesTheBundleDockIcon(String label, boolean mac, String launcher, boolean expected) {
        assertEquals(expected, NotebookWindow.usesBundleDockIcon(mac, launcher));
    }

    @Test
    void shouldLoadAboutIconAtDialogSize() {
        WindowSteps.assertIcon(NotebookWindow.applicationIcon(64), 64, 128);
    }

    @Test
    void newNotebookMenuReplacesTheDisplayedPage() throws Exception {
        FileSession editor = editor();
        editor.launch();
        window().assertMenus();
        BufferedImage original = window().markFirstPage();
        Edt.run(() -> editor.clickFile(0, "New Notebook"));
        window().assertReplaced(original);
    }

    @Test
    void openMenuLoadsAPageAndKeepsItAfterFailureOrCancellation() throws Exception {
        FileSession editor = editor();
        window().prepareImportedPage();
        editor.open();
        window().assertImportedPage();
        BufferedImage loaded = Edt.call(editor.page::page);
        editor.chooseSource("missing.tif");
        editor.open();
        editor.assertErrorContains("missing.tif");
        assertSame(loaded, Edt.call(editor.page::page));
        window().cancelOpen();
        assertSame(loaded, Edt.call(editor.page::page));
        assertNull(editor.error);
    }

    @Test
    void opensExternalFileAfterStartupDraftCheck() throws Exception {
        window().openAtStartup();
        window().assertPage("persistence/user/page.tif");
    }

    @Test
    void saveAndSaveAsTrackOnlySuccessfulDestinations() throws Exception {
        FileSession editor = editor();
        editor.launch();
        editor.chooseDestination("first.tif");
        window().stampFirstVersion();
        editor.save();
        byte[] original = Files.readAllBytes(editor.destination);

        editor.chooseDestination("second.tiff");
        editor.saveAs();
        window().stampSecondVersion();
        editor.chooseDestination("missing/failed.tif");
        editor.saveAs();
        editor.assertErrorContains("failed.tif");
        window().assertSecondStampUnsaved();
        editor.save();
        assertArrayEquals(original, Files.readAllBytes(editor.path("first.tif")));

        editor.chooseSource("second.tiff");
        editor.open();
        window().assertPage("editor/files/saved-ink.png");
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/files/save-while-writing.csv", numLinesToSkip = 1)
    void manualSaveCapturesInkAtTheClick(String label, int startX, int startY, int endX, int endY,
                                         boolean releaseDuringSave) throws Exception {
        SaveSteps steps = saves();
        steps.startWriting(startX, startY);
        steps.saveAndContinue(endX, endY, releaseDuringSave);
        steps.assertFirstSave();
        steps.undoAndRedoAcrossSave();
        steps.saveLaterInk();
    }

    @Test
    void publishedSnapshotReleasesInkBeforeBackgroundCleanup() throws Exception {
        editor().launchWithInk();
        editor().chooseDestination("notes.tif");
        window().saveAndCheckSnapshotRelease();
        editor().assertSavedInk();
    }

    @Test
    void oversizedPageCanBeSavedFromASmallerPage() throws Exception {
        editor().launchWithOneSnapshotBudget();
        saves().saveOversizedPage();
        saves().retryFromSmallerPage();
    }

    @Test
    void failedSaveCountsAgainstTheBudgetUntilDiscarded() throws Exception {
        editor().launchWithOneSnapshotBudget();
        saves().failFirstSave();
        saves().tryAnotherNameWhileFailedSnapshotIsHeld();
        editor().save();
        editor().assertSavedInk();
    }

    @Test
    void fullSaveQueueKeepsLaterInkAndAllowsRetryAfterPublication() throws Exception {
        editor().launchWithOneSnapshotBudget();
        saves().quitWithAnEditBeyondTheBudget();
        saves().saveLaterInk();
    }

    @Test
    void repeatedSaveReusesThePendingSnapshotAndPublishesEachRevisionOnceInOrder() throws Exception {
        SaveSteps steps = saves();
        steps.startWriting(3, 4);
        steps.repeatSaveThenEditAndSaveBeforeQuit();
    }

    @Test
    void unavailablePositionDatabaseStillAllowsSavingAndOpening() throws Exception {
        FileSession editor = editor();
        window().useUnavailablePositionStore();
        editor.save();
        assertTrue(Files.isRegularFile(editor.destination));
        editor.assertErrorContains("Saved saved.tif");
        editor.error = null;
        editor.open();
        assertNull(editor.error);
        assertEquals(0, Edt.call(() -> editor.page.getNotebook().currentIndex()));
    }
}
