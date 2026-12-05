package org.dustyroom.notes.fe;

import java.nio.file.Path;
import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DrawingToolsTest extends CanvasTestBase {
    @Test
    void brushPreservesPressureEndingsThroughUndoAndTiff() throws Exception {
        CanvasFixture canvas = canvas("brush");
        Edt.run(() -> {
            canvas.open();
            canvas.click("Ink brush");
            canvas.click("Blue");
            canvas.width().setValue(8);
            canvas.gesture("rising");
            canvas.assertInk("rising");
            canvas.gesture("falling");
            canvas.assertInk("fallingEdge");
            assertNotEquals(0, canvas.getPage().page().getRGB(120, 80));
            canvas.undo();
            canvas.assertInk("undone");
            canvas.redo();
            canvas.gesture("mouse");
            canvas.assertInk("mouse");
        });
        CanvasFiles.assertRegionRoundTrip(canvas, workspace.resolve("brush.tif"), 140, 140);
    }

    @Test
    void highlightsWritingAndUndoesEachToolIndependently() throws Exception {
        CanvasFixture canvas = canvas("drawing-tools");
        Edt.run(() -> {
            canvas.open();
            canvas.gesture("ink");
            canvas.click("Highlighter");
            DrawingControls.assertSettings(canvas, "highlighter");
            canvas.gesture("highlight");
            canvas.assertInk("highlighted");

            canvas.click("Pencil");
            assertEquals(100, canvas.getPage().opacity());
            canvas.getPage().setOpacity(70);
            canvas.click("Blue");
            DrawingControls.assertMouseMatchesStylus(canvas);
            canvas.editUndo();
            canvas.assertInk("pencilUndone");
            canvas.editUndo();
            canvas.assertInk("inkOnly");
            canvas.editRedo();
            canvas.editRedo();

            canvas.click("Highlighter");
            DrawingControls.assertSettings(canvas, "highlighter");
            canvas.click("Pencil");
            DrawingControls.assertSettings(canvas, "pencil");
        });
        Path file = workspace.resolve("tools.tif");
        CanvasFiles.assertToolLayers(canvas, file);
    }
}
