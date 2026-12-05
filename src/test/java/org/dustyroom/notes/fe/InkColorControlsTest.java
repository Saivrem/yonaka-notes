package org.dustyroom.notes.fe;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InkColorControlsTest extends CanvasTestBase {
    @Test
    void toolbarSettingsApplyAtPenDownAndSurviveErasing() throws Exception {
        onCanvas("color-controls", canvas -> {
            PageCanvas page = canvas.getPage();
            assertEquals(100, page.opacity());
            canvas.click("Red");
            canvas.gesture("start");
            canvas.click("Blue");
            page.setOpacity(50);
            canvas.gesture("finish");
            canvas.assertInk("red");

            canvas.gesture("dot");
            int blue = DrawingControls.assertTranslucentBlue(page);
            canvas.click("Eraser");
            canvas.gesture("dot");
            canvas.assertInk("clear");
            canvas.click("Pen");
            canvas.gesture("dot");
            assertEquals(blue, page.page().getRGB(40, 60));
            canvas.undo();
            page.setOpacity(0);
            canvas.gesture("dot");
            canvas.assertInk("clear");
            assertTrue(page.redo.isEnabled());
        });
    }
}
