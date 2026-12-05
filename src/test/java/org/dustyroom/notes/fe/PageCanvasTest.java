package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import org.dustyroom.notes.be.models.DrawingTool;
import org.dustyroom.notes.be.services.PaperRenderer;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.utils.RasterImages;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.junit.jupiter.api.Test;

import static java.awt.event.MouseEvent.*;
import static org.junit.jupiter.api.Assertions.*;

class PageCanvasTest extends EditorTestBase {
    @Test
    void mapsDoubleWidthPaperAndConnectsSparseEventsThroughRelease() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            BufferedImage page = RasterImages.filled(24, 8, Color.WHITE);
            PageCanvas canvas = new PageCanvas(new Notebook(page));
            canvas.setSize(48, 16);
            canvas.setPenWidth(1);

            pointer(canvas, MOUSE_PRESSED, BUTTON1, 2, 4);
            pointer(canvas, MOUSE_DRAGGED, NOBUTTON, 24, 4);
            pointer(canvas, MOUSE_RELEASED, BUTTON1, 40, 4);
            pointer(canvas, MOUSE_DRAGGED, NOBUTTON, 32, 8);

            for (int x = 2; x < 20; x++) {
                assertEquals(Color.BLACK.getRGB(), page.getRGB(x, 2));
            }
            assertEquals(page.getRGB(1, 2), page.getRGB(20, 2));
            assertTrue((page.getRGB(20, 2) & 255) < 64);
            assertEquals(Color.WHITE.getRGB(), page.getRGB(21, 2));

            pointer(canvas, MOUSE_PRESSED, BUTTON1, 10, 12);
            pointer(canvas, MOUSE_RELEASED, BUTTON1, 10, 12);
            assertEquals(255 * (1 - Math.PI / 4), page.getRGB(5, 6) & 255, 10);
            assertEquals(Color.WHITE.getRGB(), page.getRGB(5, 5));
            assertEquals(Color.WHITE.getRGB(), page.getRGB(6, 6));
        });
    }

    @Test
    void ignoresMarginAndSecondaryPressesAndResetsOnPageChange() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            BufferedImage page = RasterImages.filled(8, 8, Color.WHITE);
            PageCanvas canvas = new PageCanvas(new Notebook(page));
            canvas.setSize(12, 12);
            canvas.setPenWidth(1);
            pointer(canvas, MOUSE_PRESSED, BUTTON1, 0, 15);
            pointer(canvas, MOUSE_DRAGGED, NOBUTTON, 3, 3);
            pointer(canvas, MOUSE_RELEASED, BUTTON1, 3, 3);
            pointer(canvas, MOUSE_PRESSED, BUTTON3, 3, 3);
            assertEquals(Color.WHITE.getRGB(), page.getRGB(1, 1));

            pointer(canvas, MOUSE_PRESSED, BUTTON1, 5, 5);
            pointer(canvas, MOUSE_DRAGGED, NOBUTTON, 15, 5);
            assertEquals(Color.BLACK.getRGB(), page.getRGB(7, 3));
            BufferedImage next = RasterImages.filled(8, 8, Color.WHITE);
            canvas.showNotebook(new Notebook(next));
            pointer(canvas, MOUSE_RELEASED, BUTTON1, 5, 5);
            assertEquals(Color.WHITE.getRGB(), next.getRGB(3, 3));
        });
    }

    @Test
    void widthControlAffectsSubsequentStrokesOnly() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            installEditor(root);
            PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
            canvas.setSize(canvas.getPreferredSize());
            JSlider width = EditorComponents.find(root, JSlider.class);
            assertEquals(2, width.getValue());

            pointer(canvas, MOUSE_PRESSED, BUTTON1, 10, 10);
            width.setValue(5);
            pointer(canvas, MOUSE_RELEASED, BUTTON1, 30, 10);
            pointer(canvas, MOUSE_PRESSED, BUTTON1, 10, 30);
            pointer(canvas, MOUSE_RELEASED, BUTTON1, 30, 30);
            width.setValue(2);

            assertEquals(Color.BLACK.getRGB(), canvas.page().getRGB(40, 20));
            assertEquals(128, canvas.page().getRGB(40, 18) >>> 24, 1);
            assertEquals(128, canvas.page().getRGB(40, 22) >>> 24, 1);
            assertEquals(Color.BLACK.getRGB(), canvas.page().getRGB(40, 64));
            assertEquals(0, canvas.page().getRGB(40, 66));
        });
    }

    @Test
    void tabletGestureUsesPressureAndIgnoresDuplicateMouseEvents() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            BufferedImage page = RasterImages.filled(90, 40, Color.WHITE);
            PageCanvas canvas = new PageCanvas(new Notebook(page));
            canvas.setSize(canvas.getPreferredSize());
            canvas.setNativeInput(true);
            canvas.setPenWidth(9);
            pointer(canvas, MOUSE_PRESSED, BUTTON1, 10, 5);
            pointer(canvas, MOUSE_RELEASED, BUTTON1, 60, 5);
            canvas.beginStroke(new Point(10, 20), 0);
            canvas.setPenWidth(1);
            canvas.continueStroke(new Point(50, 20), 1);
            canvas.endStroke(new Point(74, 20));
            canvas.continueStroke(new Point(85, 20), 1);

            assertEquals(Color.WHITE.getRGB(), page.getRGB(30, 5));
            assertEquals(Color.WHITE.getRGB(), page.getRGB(10, 22));
            assertEquals(Color.BLACK.getRGB(), page.getRGB(65, 24));
            assertEquals(Color.WHITE.getRGB(), page.getRGB(65, 25));
            assertEquals(Color.WHITE.getRGB(), page.getRGB(85, 20));
        });
    }

    @Test
    void paintsCurrentInkDuringDrawingAndAfterEraseUndoAndRedo() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Notebook notebook = Notebook.blank(64, 32);
            PageCanvas canvas = new PageCanvas(notebook);
            canvas.setSize(64, 32);
            assertCanvasMatchesPage(canvas);

            canvas.selectTool(DrawingTool.HIGHLIGHTER);
            canvas.beginStroke(new Point(2, 12), 1);
            canvas.continueStroke(new Point(40, 12), 1);
            assertCanvasMatchesPage(canvas);
            canvas.endStroke(new Point(70, 14));
            assertCanvasMatchesPage(canvas);

            canvas.selectTool(DrawingTool.ERASER);
            canvas.beginStroke(new Point(24, 8), 1);
            canvas.endStroke(new Point(24, 16));
            assertCanvasMatchesPage(canvas);
            canvas.undo.actionPerformed(null);
            assertCanvasMatchesPage(canvas);
            canvas.redo.actionPerformed(null);
            assertCanvasMatchesPage(canvas);
        });
    }

    @Test
    void mouseEraserMatchesPreviewAndPreservesPenSize() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            BufferedImage ink = RasterImages.filled(48, 32, Color.BLACK);
            try (Notebook notebook = new Notebook(ink)) {
                PageCanvas canvas = new PageCanvas(notebook);
                canvas.setSize(canvas.getPreferredSize());
                canvas.selectTool(DrawingTool.ERASER);
                assertEquals(2.4, canvas.previewWidth(), 1e-9);
                pointer(canvas, MOUSE_PRESSED, BUTTON1, 8, 16);
                pointer(canvas, MOUSE_RELEASED, BUTTON1, 40, 16);
                double erasedWidth = 0;
                for (int y = 0; y < ink.getHeight(); y++) {
                    erasedWidth += 1 - (canvas.page().getRGB(24, y) >>> 24) / 255.0;
                }
                assertEquals(2.4, erasedWidth, 0.13);
                canvas.selectTool(DrawingTool.PEN);
                assertEquals(2, canvas.previewWidth());
            }
        });
    }

    @Test
    void hoveringPreviewsTheZoomedDiameterWithoutEditingInk() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try (Notebook notebook = Notebook.blank(64, 64)) {
                PageCanvas canvas = new PageCanvas(notebook);
                canvas.setSize(128, 128);
                canvas.setPenWidth(4);
                pointer(canvas, MouseEvent.MOUSE_MOVED, MouseEvent.NOBUTTON, 32, 32);
                BufferedImage screen = new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB);
                Graphics2D graphics = screen.createGraphics();
                try {
                    canvas.paint(graphics);
                } finally {
                    graphics.dispose();
                }
                assertEquals(Color.DARK_GRAY.getRGB(), screen.getRGB(32, 32));
                assertEquals(Color.WHITE.getRGB(), screen.getRGB(38, 32));
                assertFalse(notebook.isModified());
                assertEquals(0, notebook.page().getRGB(16, 16));
                assertCanvasMatchesPage(canvas);
            }
        });
    }

    private static void assertCanvasMatchesPage(PageCanvas canvas) {
        pointer(canvas, MouseEvent.MOUSE_EXITED, MouseEvent.NOBUTTON, -1, -1);
        Notebook notebook = canvas.notebook();
        int width = canvas.getWidth();
        int height = canvas.getHeight();
        BufferedImage expected = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D sheet = expected.createGraphics();
        try {
            sheet.scale((double) width / canvas.page().getWidth(), (double) height / canvas.page().getHeight());
            PaperRenderer.paint(sheet, canvas.page(), notebook.cachedBackground(notebook.currentIndex()),
                    notebook.paper(notebook.currentIndex()), canvas.page().getWidth(), canvas.page().getHeight(), canvas.density());
        } finally {
            sheet.dispose();
        }

        BufferedImage actual = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D screen = actual.createGraphics();
        try {
            canvas.paint(screen);
        } finally {
            screen.dispose();
        }
        assertArrayEquals(expected.getRGB(0, 0, width, height, null, 0, width),
                actual.getRGB(0, 0, width, height, null, 0, width));
    }

    private static void pointer(PageCanvas canvas, int type, int button, int x, int y) {
        int modifiers = type == MOUSE_DRAGGED ? BUTTON1_DOWN_MASK : 0;
        canvas.dispatchEvent(new MouseEvent(canvas, type, 0, modifiers, x, y, 1, false, button));
    }
}
