package org.dustyroom.notes.fe;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.assertFalse;

class InkSelectionTest extends CanvasTestBase {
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
