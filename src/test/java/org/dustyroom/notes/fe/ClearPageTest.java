package org.dustyroom.notes.fe;

import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

class ClearPageTest extends CanvasTestBase {
    @Test
    void clearsOnlyCurrentInkAndRoundTripsWithPaper() throws Exception {
        CanvasFixture canvas = canvas("clear-page");
        Edt.run(() -> {
            canvas.open();
            canvas.click("Clear page ink");
            assertFalse(canvas.getPage().getNotebook().isModified());
            CanvasFiles.prepareMarkedGridPage(canvas);
            canvas.click("Clear page ink");
            canvas.assertInk("cleared");
            canvas.undo();
            canvas.assertInk("undone");
            canvas.redo();
            canvas.assertInk("cleared");
        });
        CanvasFiles.assertClearedGridRoundTrip(canvas, workspace.resolve("cleared.tif"));
    }
}
