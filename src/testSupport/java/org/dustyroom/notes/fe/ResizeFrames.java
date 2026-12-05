package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.utils.RasterImages;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.editor.Edt;
import org.dustyroom.notes.support.notebook.RasterChecks;

import static org.junit.jupiter.api.Assertions.*;

final class ResizeFrames {
    private final JRootPane root = new JRootPane();
    private final PageCanvas canvas;
    private final PageWorkspace workspace;
    private final BufferedImage original;
    private final Map<String, Dimension> sizes;

    ResizeFrames(PageCanvas canvas, BufferedImage original, Map<String, Dimension> sizes) {
        this.canvas = canvas;
        this.original = original;
        this.sizes = sizes;
        workspace = new PageWorkspace(canvas);
        root.setContentPane(new JScrollPane(workspace));
    }

    private void resize(String state) {
        root.setSize(sizes.get(state));
        EditorComponents.layout(root);
    }

    private BufferedImage frame(double dpi, Consumer<Graphics2D> paint) {
        BufferedImage frame = new BufferedImage((int) Math.ceil(canvas.getWidth() * dpi),
                (int) Math.ceil(canvas.getHeight() * dpi), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = frame.createGraphics();
        try {
            graphics.setColor(Color.MAGENTA);
            graphics.fillRect(0, 0, frame.getWidth(), frame.getHeight());
            graphics.scale(dpi, dpi);
            Rectangle visible = canvas.getVisibleRect();
            assertFalse(visible.isEmpty());
            graphics.clip(visible);
            paint.accept(graphics);
        } finally {
            graphics.dispose();
        }
        return frame;
    }

    private BufferedImage expected(double dpi, BufferedImage sheet) {
        return frame(dpi, graphics -> {
            graphics.scale((double) canvas.getWidth() / sheet.getWidth(), (double) canvas.getHeight() / sheet.getHeight());
            graphics.drawImage(sheet, 0, 0, null);
        });
    }

    private void assertFrame(double dpi, BufferedImage sheet) {
        RasterChecks.assertPixels(expected(dpi, sheet), frame(dpi, canvas::paint), "Visible sheet at " + dpi + "x DPI");
    }

    private BufferedImage grow() {
        resize("narrow");
        assertFrame(1, original);
        resize("wider");
        frame(1, canvas::paint);
        Rectangle source = canvas.getVisibleRect();
        int sourceHeight = canvas.getHeight();
        resize("tall");
        BufferedImage actual = frame(1, canvas::paint);
        BufferedImage expected = expected(1, original);
        int top = (int) Math.ceil(source.getMaxY() * canvas.getHeight() / sourceHeight) + 1;
        Rectangle exposed = canvas.getVisibleRect().intersection(new Rectangle(0, top, canvas.getWidth(), canvas.getHeight()));
        int markerY = 12 * canvas.getHeight() / original.getHeight();
        assertTrue(exposed.contains(markerY, markerY), "Colored ink from below the original viewport is exposed");
        RasterChecks.assertPixels(expected.getSubimage(exposed.x, exposed.y, exposed.width, exposed.height),
                actual.getSubimage(exposed.x, exposed.y, exposed.width, exposed.height), "Newly exposed sheet");
        return actual;
    }

    private BufferedImage shrink() {
        resize("smaller");
        frame(1, canvas::paint);
        resize("smallest");
        return frame(1, canvas::paint);
    }

    void maximizeAndRestore() throws Exception {
        assertSettles(true);
        assertSettles(false);
    }

    void restoreOriginalSize() throws Exception {
        assertSettles(true);
        Edt.run(() -> {
            resize("smaller");
            frame(1, canvas::paint);
            resize("narrow");
            try (CanvasRepaint repaint = new CanvasRepaint(canvas)) {
                BufferedImage preview = frame(1, canvas::paint);
                BufferedImage target = expected(1, original);
                assertFalse(Arrays.equals(RasterChecks.pixels(target), RasterChecks.pixels(preview)),
                        "The original size was reached through a resize preview");
                repaint.assertRequested();
                assertFrame(1, original);
            }
        });
    }

    private void assertSettles(boolean growing) throws Exception {
        try (CanvasRepaint repaint = Edt.call(() -> {
            BufferedImage actual = growing ? grow() : shrink();
            BufferedImage target = expected(1, original);
            boolean exact = Arrays.equals(RasterChecks.pixels(target), RasterChecks.pixels(actual));
            if (growing && original.getRGB(0, 0) != Color.WHITE.getRGB()) {
                assertFalse(exact, "The dark resize showed an intermediate frame");
            }
            if (exact) {
                return null;
            }
            return new CanvasRepaint(canvas);
        })) {
            if (repaint != null) {
                repaint.await();
            }
            Edt.run(() -> assertFrame(1, original));
        }
    }

    void changeDpiAndZoom() {
        grow();
        resize("smaller");
        assertFrame(2, original);
        workspace.setZoom(ZoomMode.MANUAL, 175);
        EditorComponents.layout(root);
        assertFrame(1.5, original);
    }

    void replaceDocument() {
        grow();
        BufferedImage other = RasterImages.filled(original.getWidth(), original.getHeight(), Color.BLUE);
        try (Notebook document = new Notebook(other)) {
            canvas.showNotebook(document);
            resize("smaller");
            assertFrame(1, other);
        }
    }

    void switchPageWhileDisabled() throws IOException {
        Notebook notebook = canvas.getNotebook();
        BufferedImage blue = RasterImages.filled(original.getWidth(), original.getHeight(), Color.BLUE);
        notebook.appendImage(blue);
        notebook.select(0);
        resize("narrow");
        assertFrame(1, original);

        canvas.setEnabled(false);
        resize("wider");
        frame(1, canvas::paint);
        // The file worker activates the sheet before its completion callback reaches the EDT.
        notebook.select(1);
        resize("tall");
        assertFrame(1, blue);
    }

    void drawAndUndo() {
        grow();
        Point mark = new Point(canvas.getWidth() / 2, canvas.getHeight() / 2);
        canvas.setPenColor(Color.RED);
        canvas.setPenWidth(4);
        canvas.beginStroke(mark, 1);
        canvas.pointerAt(null);
        BufferedImage active = frame(1, canvas::paint);
        assertEquals(Color.RED.getRGB(), active.getRGB(mark.x, mark.y), "First stroke visible while pressed");
        canvas.endStroke(mark);
        canvas.pointerAt(null);
        resize("smaller");
        BufferedImage resized = frame(1, canvas::paint);
        assertEquals(Color.RED.getRGB(), resized.getRGB(canvas.getWidth() / 2, canvas.getHeight() / 2),
                "First stroke survives the next resize");
        assertTrue(canvas.undo.isEnabled());
        canvas.undo.actionPerformed(null);
        resize("smallest");
        assertFrame(1, original);
    }
}
