package org.dustyroom.notes.fe;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.assertFalse;

class InkSelectionTest extends CanvasTestBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/controls/pointer-focus.csv", numLinesToSkip = 1)
    void pointerActionsPreserveKeyboardNavigation(String button) throws Exception {
        onCanvas("selection", canvas -> canvas.assertPointerFocusPolicy(button));
    }

    @Test
    void clearDropsFrameKeepsToolAndRestoresAllSelectedInkInOneUndo() throws Exception {
        onCanvas("selection", canvas -> {
            CanvasFiles.placeInk(canvas, "editor/images/red-square.png", 48, 48);
            CanvasFiles.placeInk(canvas, "editor/images/red-square.png", 23, 24);
            canvas.selectEraserAndActivateSelection();
            canvas.gesture("select");
            canvas.click("Clear page ink");
            canvas.assertInk("partialClear");
            canvas.assertSelectionActive();
            canvas.assertRenderedPage();
            canvas.editUndo();
            canvas.assertInk("beforePartialClear");
        });
    }

    @Test
    void clearWithoutFrameClearsSheetAndKeepsSelectionTool() throws Exception {
        onCanvas("selection", canvas -> {
            CanvasFiles.placeInk(canvas, "editor/images/red-square.png", 48, 48);
            CanvasFiles.placeInk(canvas, "editor/images/red-square.png", 23, 24);
            canvas.selectEraserAndActivateSelection();
            canvas.click("Clear page ink");
            canvas.assertInk("fullClear");
            canvas.assertSelectionActive();
            canvas.editUndo();
            canvas.assertInk("beforePartialClear");
        });
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/controls/selection-entry.csv", numLinesToSkip = 1)
    void selectionPreviewsCancelsAndCommitsThroughCanvas(String entry) throws Exception {
        onCanvas("selection", canvas -> {
            CanvasFiles.placeInk(canvas, "editor/images/red-square.png", 30, 30);
            canvas.chooseSelection(entry);
            canvas.gesture("select");
            assertFalse(canvas.getPage().getNotebook().isModified());
            canvas.gesture("preview");
            canvas.assertInk("source");
            canvas.assertPreview("preview");

            canvas.escape();
            canvas.gesture("release");
            assertFalse(canvas.getPage().getNotebook().isModified());
            canvas.assertPreview("cancelled");
            canvas.gesture("move");
            canvas.assertInk("moved");
            canvas.editUndo();
            assertFalse(canvas.getPage().getNotebook().isModified());
            canvas.assertInk("undone");
            canvas.resumeWriting();
        });
    }
}
