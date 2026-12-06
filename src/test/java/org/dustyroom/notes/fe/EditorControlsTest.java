package org.dustyroom.notes.fe;

import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.*;

@Isolated("Checks drawing-tool paint states under the shipped Swing themes")
class EditorControlsTest extends FileWorkflowBase {
    @Test
    void exportsTemplateAfterCheckingTheDestination() throws Exception {
        editor().launch();
        Path destination = controls().templateDestination();
        controls().exportTemplate(destination);
        assertNotNull(ImageIO.read(destination.toFile()));
    }

    @Test
    void toolbarSaveWritesTheNotebookWithItsInk() throws Exception {
        editor().launchWithInk();
        editor().chooseDestination("handwriting.tif");
        controls().saveUsingToolbar();
        editor().assertSavedInk();
    }

    @Test
    void historyAndZoomMatchTheToolButtonHeight() throws Exception {
        controls().launch();
        controls().assertToolbarDimensions();
    }

    @Test
    void paperMenuAndToolbarFollowTheActiveSheet() throws Exception {
        ControlSteps controls = controls();
        controls.launch();
        controls.selectDotsFromToolbar();
        controls.assertDotsSelection();
        controls.selectGridFromMenu();
        controls.history(0);
        controls.assertPickerLabel("Dots ▾");
        controls.history(1);
        controls.assertGridAccessibleAndDisable();
    }

    @Test
    void libraryChoiceAppliesImageAndShowsItsFilename() throws Exception {
        controls().launch();
        controls().openLibrary();
        controls().chooseLibraryPaper();
        controls().assertUndoableImage("Renamed sheet");
    }

    @Test
    void worksheetPickerAppliesKanaAsUndoableImagePaper() throws Exception {
        controls().launch();
        controls().chooseKanaPaper();
        controls().assertUndoableImage("あいうえお");
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/controls/worksheet-choices.csv", numLinesToSkip = 1)
    void paperTemplatesCanBeAppliedFromEitherMenu(String label, String template, String menu) throws Exception {
        controls().launch();
        controls().assertTemplateMenus();
        controls().chooseTemplate(template, menu);
        controls().assertTemplate(template);
    }

    @Test
    void musicTemplateCanBeSavedWithSeparateInkAndOriginalLayers() throws Exception {
        controls().launch();
        controls().chooseTemplate("Manuscript paper", "page");
        Path saved = controls().saveMusicWithInk();
        controls().assertSavedMusic(saved);
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/controls/themes.csv", numLinesToSkip = 1)
    void selectedFrameAndArmedGlyphUseSeparatePaintStates(String theme) throws Exception {
        ToolChoiceChecks.assertToolStates(theme);
    }
}
