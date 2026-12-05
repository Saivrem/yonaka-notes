package org.dustyroom.notes.fe;

import java.awt.Point;
import java.awt.image.BufferedImage;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.DrawingTool;
import javax.swing.JMenu;
import javax.swing.JButton;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InkHistoryMenuTest extends EditorTestBase {
    @Test
    void menuUndoesAWholePressureGestureAndRestoresAnErasedTap() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            installEditor(root);
            PageCanvas page = EditorComponents.find(root, PageCanvas.class);
            page.setSize(page.getPreferredSize());
            JMenu edit = root.getJMenuBar().getMenu(1);
            assertEquals("Edit", edit.getText());
            assertFalse(edit.getItem(0).isEnabled());
            page.beginStroke(new Point(10, 10), 0.2);
            page.continueStroke(new Point(25, 20), 0.6);
            page.endStroke(new Point(40, 30));
            int[] drawn = pixels(page);
            ZoomControl zoom = EditorComponents.find(EditorComponents.find(root, PenToolbar.class), ZoomControl.class);
            JButton undo = (JButton) zoom.getParent().getComponent(0);
            JButton redo = (JButton) zoom.getParent().getComponent(1);
            assertSame(edit.getItem(0).getAction(), undo.getAction());
            assertSame(edit.getItem(1).getAction(), redo.getAction());
            undo.doClick();
            assertArrayEquals(new int[drawn.length], pixels(page));
            assertFalse(edit.getItem(0).isEnabled());
            assertTrue(redo.isEnabled());
            redo.doClick();
            assertArrayEquals(drawn, pixels(page));
            page.selectTool(DrawingTool.ERASER);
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

    @Test
    void undoMenuRestoresSingleSpilledClearThroughFileWorker() throws Exception {
        BufferedImage image = new BufferedImage(2816, 2816, BufferedImage.TYPE_INT_RGB);
        try (Notebook book = new Notebook(image)) {
            book.clearInk();
            assertTimeoutPreemptively(Duration.ofSeconds(10), () -> {
                while (book.replayActiveInk(false)) {
                    book.redo();
                    Thread.sleep(10);
                }
            });
            JRootPane root = new JRootPane();
            CountDownLatch ready = new CountDownLatch(1);
            SwingUtilities.invokeAndWait(() -> {
                NotebookFiles files = installEditor(root);
                PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
                canvas.showNotebook(book);
                files.addPropertyChangeListener("enabled", event -> {
                    if (files.isEnabled()) {
                        ready.countDown();
                    }
                });
                root.getJMenuBar().getMenu(1).getItem(0).doClick();
                assertFalse(canvas.isEnabled());
            });
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> {
                PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
                assertTrue(canvas.isEnabled());
                assertTrue(canvas.redo.isEnabled());
                assertEquals(0xff000000, canvas.page().getRGB(2815, 2815));
                canvas.setSize(canvas.getPreferredSize());
                canvas.selectTool(DrawingTool.ERASER);
                Point dot = new Point(12, 12);
                canvas.beginStroke(dot, 1);
                canvas.endStroke(dot);
                assertFalse(canvas.redo.isEnabled());
            });
        }
    }

    private static int[] pixels(PageCanvas page) {
        return page.page().getRGB(0, 0, 96, 80, null, 0, 96);
    }
}
