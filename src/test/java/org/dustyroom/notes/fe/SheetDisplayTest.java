package org.dustyroom.notes.fe;

import java.nio.file.Path;
import org.dustyroom.notes.support.ProfileTestBase;
import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

@Isolated("Changes the Swing look and feel")
class SheetDisplayTest extends ProfileTestBase {
    private DisplayFixture sheet;

    @BeforeEach
    void openSheet() throws Exception {
        sheet = own(Edt.call(DisplayFixture::new));
    }

    @Test
    void switchesLiveAndSavesIdenticalColorLayers() throws Exception {
        Path light = workspace.resolve("light.tif");
        Path dark = workspace.resolve("dark.tif");
        sheet.save(light);
        sheet.theme("ayu-dark");
        sheet.assertDisplay("dark");
        sheet.save(dark);
        sheet.assertClippedPaintMatchesFull();
        sheet.theme("ayu-light");
        sheet.assertDisplay("light");
        sheet.assertStoredLayers(light, dark);
    }

    @ParameterizedTest(name = "{0} maximize and restore")
    @CsvFileSource(resources = "/editor/controls/themes.csv", numLinesToSkip = 1)
    void exposesNewSheetAreaAndRequestsAnExactFinalFrame(String theme) throws Exception {
        sheet.resizeFrames(theme).maximizeAndRestore();
    }

    @Test
    void requestsTheExactSheetAsSoonAsTheWindowReachesItsOriginalSize() throws Exception {
        sheet.resizeFrames("ayu-dark").restoreOriginalSize();
    }

    @ParameterizedTest(name = "{0} display scale and zoom")
    @CsvFileSource(resources = "/editor/controls/themes.csv", numLinesToSkip = 1)
    void drawsAtTheNewDpiAndManualZoom(String theme) throws Exception {
        ResizeFrames frames = sheet.resizeFrames(theme);
        Edt.run(frames::changeDpiAndZoom);
    }

    @Test
    void showsOnlyTheNewDocumentDuringResize() throws Exception {
        ResizeFrames frames = sheet.resizeFrames("ayu-dark");
        Edt.run(frames::replaceDocument);
    }

    @Test
    void showsOnlyTheActivePageWhileNavigationFinishesDuringResize() throws Exception {
        ResizeFrames frames = sheet.resizeFrames("ayu-dark");
        Edt.run(frames::switchPageWhileDisabled);
    }

    @Test
    void showsTheFirstStrokeAndItsUndoDuringResize() throws Exception {
        ResizeFrames frames = sheet.resizeFrames("ayu-dark");
        Edt.run(frames::drawAndUndo);
    }
}
