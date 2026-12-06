package org.dustyroom.notes.fe;

import java.awt.Point;
import org.dustyroom.notes.support.editor.ViewportState;
import org.junit.jupiter.api.Test;

class PageWorkspaceTest extends CanvasTestBase {
    @Test
    void modifiedWheelZoomsAroundPointerFromFitHeight() throws Exception {
        onCanvas("viewport", canvas -> new ViewportFixture(canvas.getPage()).wheelFromFitHeight(200, 480));
    }

    @Test
    void fitsWholeSheetAndKeepsManualZoomWhenResizing() throws Exception {
        onCanvas("viewport", canvas -> {
            ViewportFixture viewport = new ViewportFixture(canvas.getPage());
            viewport.fitWindow(400, 230);
            viewport.enterZoom("150%");
            viewport.assertManualZoom("150%");
            viewport.enterZoom("0");
            viewport.assertManualZoom("150%");

            viewport.resize(200, 220);
            assertByExpected("editor/viewport/small.json", ViewportState.class, viewport.state());
            viewport.panAndDraw(new Point(35, 42), new Point(64, 57));
            canvas.assertInk("scrollMark");
            viewport.resize(640, 700);
            assertByExpected("editor/viewport/large.json", ViewportState.class, viewport.state());
            viewport.assertCenteredOverRaster(240, 320);
        });
    }
}
