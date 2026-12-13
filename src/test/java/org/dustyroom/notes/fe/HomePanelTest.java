package org.dustyroom.notes.fe;

import java.awt.event.MouseEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class HomePanelTest extends FileWorkflowBase {
    @Test
    void homeRestoresTheLastSelectedLayoutOnLaunch() throws Exception {
        HomePanelSteps home = home();
        home.launchWithNotebook();
        home.assertLayout("Grid");
        home.selectLayout("List");
        home.relaunch();
        home.assertLayout("List");
        home.selectLayout("Grid");
        home.relaunch();
        home.assertLayout("Grid");
    }

    @Test
    void resettingLocalSettingsRestoresTheGrid() throws Exception {
        HomePanelSteps home = home();
        home.launchWithNotebook();
        home.selectLayout("List");
        home.resetSettings();
        home.relaunch();
        home.assertLayout("Grid");
    }

    @Test
    void mottoSitsBelowTheTitleAtTheSameLeadingEdge() throws Exception {
        home().launch();
        home().assertMotto();
    }

    @Test
    void firstStrokeUpdatesTheThumbnailInASecondNotebookCreatedFromHome() throws Exception {
        HomePanelSteps home = home();
        home.launch();
        home.openNewNotebook();
        home.tryReturnHome();
        home.openNewNotebook();
        home.assertFirstStrokeChangesThumbnail();
    }

    @Test
    void homeProtectsUnsavedInkAndReopensAnEditedNotebook() throws Exception {
        HomePanelSteps home = home();
        home.launch();
        home.assertWelcomeActions();
        home.assertNewNotebookMenu();
        home.returnFromBlankNotebook();
        home.drawInNewNotebook();

        home.tryReturnHome();
        home.assertEditingUnsavedInk();
        editor().decision = SaveDecision.SAVE;
        home.tryReturnHome();
        home.assertEditingUnsavedInk();
        editor().chooseDestination("notebook.tiff");
        home.tryReturnHome();
        home.assertSavedCard();

        home.inspectGridAndSwitchToList();
        home.saveEditedDetails();
        home.assertSavedDetails();
        byte[] saved = home.savedBytes();
        home.reopenCard();
        home.discardReopenedEdits();
        assertArrayEquals(saved, home.savedBytes());
    }

    @Test
    void aPendingFirstSaveCanBeRetriedWhileAnotherNotebookIsBeingEdited() throws Exception {
        HomePanelSteps home = home();
        home.launchWithNotebook();
        home.drawInNewNotebook();
        home.saveToUnavailableFolderAndReturn();
        home.awaitPendingCardWithRetry();
        home.openPendingThenChooseExisting();
        home.drawInExistingNotebook();
        home.restoreFolderAndRetry();
        home.assertExistingNotebookStillActive();
    }

    @Test
    void homeProtectsBothNamesOfASavingNotebookUntilPublication() throws Exception {
        HomePanelSteps home = home();
        home.launchWithLinkTo("notebook.tiff");
        home.assertSavingNotebookAndLinkProtected();
        home.assertLinkedNotebookAvailableAfterSave();
    }

    @Test
    void editingDetailsThroughALinkRefreshesTheOriginalBeforeItsNextEdit() throws Exception {
        HomePanelSteps home = home();
        home.launchLinkedCards("notebook.tiff");
        home.saveCoverThroughLink();
        home.assertCoverOnOriginalOnly();
        home.renameInspectedNotebook();
        home.assertSavedDetails();
    }

    @Test
    void savingDetailsRechecksALinkRedirectedAfterLoadingHome() throws Exception {
        HomePanelSteps home = home();
        home.launchWithLinkTo("other.tiff");
        home.redirectLinkWhileEditingDetails();
        home.assertPendingTitlePreserved();
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/files/failed-destinations.csv", numLinesToSkip = 1)
    void homeKeepsSeparateCardsForNamesDifferingOnlyInCase(String label, String first, String second) throws Exception {
        HomePanelSteps home = home();
        home.launch();
        home.showSeparateEntries(first, second);
        home.assertBothCardsLockedDuringInspection(first, second);
    }

    @Test
    void detailsButtonsAlignAcrossWrappedTitlesAndUseTheirOwnNotebook() throws Exception {
        cards().showCards("short", "wrapped", true, true);
        cards().assertAlignedDetails();
        cards().inspectSecondAndOpenFirst();
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/home/layouts.csv", numLinesToSkip = 1)
    void bothLayoutsOfferHideFirstAndDeleteForTheSelectedCard(String layout, boolean grid) throws Exception {
        cards().showCards("first", "second", grid, false);
        cards().assertRemovalChoices();
    }

    @Test
    void stationaryHoverShowsDescriptionInsideCoverAndMovementDismissesIt() throws Exception {
        cards().showHoverCard();
        cards().movePointer(MouseEvent.MOUSE_ENTERED);
        cards().awaitDescription();
        cards().movePointer(MouseEvent.MOUSE_MOVED);
        cards().awaitDescription();
        cards().movePointer(MouseEvent.MOUSE_EXITED);
    }
}
