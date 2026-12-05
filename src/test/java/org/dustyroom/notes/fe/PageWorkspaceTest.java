package org.dustyroom.notes.fe;

import java.awt.Dimension;
import java.awt.Point;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.utils.RasterImages;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PageWorkspaceTest {
    @Test
    void fitsWholeSheetAndKeepsManualZoomWhenResizing() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Notebook notebook = new Notebook(RasterImages.blank(240, 320));
            PageCanvas canvas = new PageCanvas(notebook);
            PageWorkspace workspace = new PageWorkspace(canvas);
            JScrollPane scroll = new JScrollPane(workspace);
            workspace.setZoom(PageWorkspace.Mode.FIT_WINDOW, 100);
            layout(scroll, workspace, 400, 230);
            assertTrue(canvas.getX() > canvas.getY());
            assertFalse(scroll.getHorizontalScrollBar().isVisible());
            assertFalse(scroll.getVerticalScrollBar().isVisible());
            assertEquals(0.75, (double) canvas.getWidth() / canvas.getHeight(), 0.01);

            ZoomControl zoom = new ZoomControl(workspace);
            javax.swing.JTextField percent = EditorComponents.find(zoom, javax.swing.JTextField.class);
            percent.setText("150%");
            percent.postActionEvent();
            assertEquals(PageWorkspace.Mode.MANUAL, workspace.mode());
            percent.setText("0");
            percent.postActionEvent();
            assertEquals("150%", percent.getText());
            layout(scroll, workspace, 200, 220);
            assertTrue(scroll.getHorizontalScrollBar().isVisible());
            assertTrue(scroll.getVerticalScrollBar().isVisible());
            assertEquals(new Dimension(360, 480), canvas.getSize());
            scroll.getViewport().setViewPosition(new Point(35, 42));
            assertFalse(notebook.isModified());
            Point mark = SwingUtilities.convertPoint(scroll.getViewport(), 64, 57, canvas);
            canvas.setPenWidth(5);
            canvas.beginStroke(mark, 1);
            canvas.endStroke(mark);
            assertEquals(java.awt.Color.BLACK.getRGB(), notebook.page().getRGB(60, 60));

            layout(scroll, workspace, 640, 700);
            assertFalse(scroll.getHorizontalScrollBar().isVisible());
            assertFalse(scroll.getVerticalScrollBar().isVisible());
            assertEquals(new Dimension(360, 480), canvas.getSize());
            assertTrue(canvas.getX() > 0 && canvas.getY() > 0);
            assertEquals(240, notebook.page().getWidth());
            assertEquals(320, notebook.page().getHeight());
        });
    }

    private static void layout(JScrollPane scroll, PageWorkspace workspace, int width, int height) {
        scroll.setSize(width, height);
        scroll.doLayout();
        scroll.getViewport().doLayout();
        workspace.doLayout();
    }
}
