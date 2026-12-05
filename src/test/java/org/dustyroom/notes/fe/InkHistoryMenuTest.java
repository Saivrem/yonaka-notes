package org.dustyroom.notes.fe;

import org.dustyroom.notes.be.models.DrawingTool;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InkHistoryMenuTest extends CanvasTestBase {
    @Test
    void menuUndoesAWholePressureGestureAndRestoresAnErasedTap() throws Exception {
        onCanvas("history-menu", canvas -> {
            HistoryControls history = new HistoryControls(canvas);
            assertEquals("Edit", canvas.edit().getText());
            assertFalse(canvas.edit().getItem(0).isEnabled());
            canvas.gesture("pressure");
            history.captureGesture();
            canvas.historyButton(0).doClick();
            history.assertEmptyUndo();
            canvas.historyButton(1).doClick();
            history.assertRestored();

            canvas.getPage().selectTool(DrawingTool.ERASER);
            canvas.gesture("erase");
            history.assertErasedTap();
            canvas.getPage().setEnabled(false);
            assertFalse(canvas.edit().getItem(0).isEnabled());
            canvas.getPage().setEnabled(true);
            canvas.editUndo();
            history.assertRestored();
        });
    }

    @Test
    void undoMenuRestoresSingleSpilledClearThroughFileWorker() throws Exception {
        CanvasFixture canvas = canvas("history-menu");
        try (Notebook book = HistoryControls.spilledClear()) {
            new HistoryControls(canvas).undoThroughWorker(book);
            Edt.run(() -> {
                PageCanvas page = canvas.getPage();
                assertTrue(page.isEnabled());
                assertTrue(page.redo.isEnabled());
                canvas.assertInk("restored");
                page.setSize(page.getPreferredSize());
                page.selectTool(DrawingTool.ERASER);
                canvas.gesture("tap");
                assertFalse(page.redo.isEnabled());
            });
        }
    }
}
