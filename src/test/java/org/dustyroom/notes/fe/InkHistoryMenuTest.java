package org.dustyroom.notes.fe;

import java.awt.Point;
import javax.swing.JMenu;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InkHistoryMenuTest {
    @Test
    void menuUndoesAWholePressureGestureAndRestoresAnErasedTap() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            NotebookWindow.installEditor(root);
            PageCanvas page = EditorComponents.find(root, PageCanvas.class);
            page.setSize(page.getPreferredSize());
            JMenu edit = root.getJMenuBar().getMenu(1);
            assertEquals("Edit", edit.getText());
            assertFalse(edit.getItem(0).isEnabled());
            page.beginStroke(new Point(10, 10), 0.2);
            page.continueStroke(new Point(25, 20), 0.6);
            page.endStroke(new Point(40, 30));
            int[] drawn = pixels(page);
            edit.getItem(0).doClick();
            assertArrayEquals(new int[drawn.length], pixels(page));
            assertFalse(edit.getItem(0).isEnabled());
            edit.getItem(1).doClick();
            assertArrayEquals(drawn, pixels(page));
            page.selectTool(org.dustyroom.notes.be.models.DrawingTool.ERASER);
            page.beginStroke(new Point(25, 20), 1);
            page.endStroke(new Point(25, 20));
            assertNotEquals(drawn[40 * 96 + 50], page.page().getRGB(50, 40));
            page.setEnabled(false);
            assertFalse(edit.getItem(0).isEnabled());
            page.setEnabled(true);
            edit.getItem(0).doClick();
            assertArrayEquals(drawn, pixels(page));
        });
    }

    private static int[] pixels(PageCanvas page) {
        return page.page().getRGB(0, 0, 96, 80, null, 0, 96);
    }
}
