package org.dustyroom.notes.fe;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

class InkSelectionTest extends CanvasTestBase {
    @Test
    void toolbarSelectionPreviewsCancelsAndCommitsThroughCanvas() throws Exception {
        onCanvas("selection", canvas -> {
            CanvasFiles.placeInk(canvas, "editor/images/red-square.png", 30, 30);
            canvas.click("Selection");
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
        });
    }
}
