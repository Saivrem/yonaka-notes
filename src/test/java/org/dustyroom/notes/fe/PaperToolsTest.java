package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.*;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PaperToolsTest extends EditorTestBase {
    @Test
    void toolbarPersistsPaperAndEraserRevealsTheUnchangedPattern() throws Exception {
        JRootPane root = new JRootPane();
        for (Paper preset : new Paper[]{Paper.GRID, Paper.DOTS, Paper.RULED, Paper.PLAIN}) {
            CountDownLatch changed = new CountDownLatch(1);
            SwingUtilities.invokeAndWait(() -> {
                if (root.getJMenuBar() == null) {
                    installEditor(root);
                }
                PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
                canvas.setSize(canvas.getPreferredSize());
                canvas.addPropertyChangeListener("page", event -> changed.countDown());
                EditorComponents.button(root, preset.toString()).doClick();
            });
            assertTrue(changed.await(5, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> {
                PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
                assertEquals(preset, canvas.getNotebook().paper(0));
                BufferedImage before = painted(canvas);
                int plain = Color.WHITE.getRGB();
                assertEquals(preset == Paper.PLAIN, before.getRGB(24, 24) == plain);
                assertEquals(preset != Paper.GRID, before.getRGB(24, 13) == plain);
                assertEquals(preset == Paper.DOTS || preset == Paper.PLAIN, before.getRGB(13, 24) == plain);
                selectTool(root, "Pen");
                Point point = new Point(24, 24);
                canvas.setPenWidth(9);
                canvas.beginStroke(point, 1);
                canvas.endStroke(point);
                assertEquals(Color.BLACK.getRGB(), painted(canvas).getRGB(24, 24));
                selectTool(root, "Eraser");
                canvas.beginStroke(point, 1);
                canvas.endStroke(point);
                assertEquals(0, canvas.page().getRGB(52, 48));
                assertEquals(before.getRGB(24, 24), painted(canvas).getRGB(24, 24));
            });
        }
    }

    @Test
    void allSizesTaperPenAndEraserAcrossOneGesture() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            installEditor(root);
            PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
            canvas.setSize(canvas.getPreferredSize());
            JSlider size = EditorComponents.find(root, JSlider.class);
            int[] maxima = {2, 3, 5};
            for (int i = 0; i < maxima.length; i++) {
                size.setValue(maxima[i]);
                for (boolean erasing : new boolean[]{false, true}) {
                    Graphics2D ink = canvas.page().createGraphics();
                    try {
                        ink.setColor(erasing ? Color.BLACK : Color.WHITE);
                        ink.fillRect(0, 0, 480, 128);
                    } finally {
                        ink.dispose();
                    }
                    selectTool(root, erasing ? "Eraser" : "Pen");
                    canvas.beginStroke(new Point(24, 32), 0);
                    canvas.continueStroke(new Point(64, 32), 0);
                    canvas.continueStroke(new Point(96, 32), 0.5);
                    canvas.continueStroke(new Point(144, 32), 0.5);
                    canvas.continueStroke(new Point(176, 32), 1);
                    canvas.endStroke(new Point(224, 32));

                    double factor = erasing ? 1.2 : 1;
                    // The raster samples each edge on an eighth-pixel grid at 2x density.
                    double tolerance = erasing ? 0.065 : 0.01;
                    assertEquals(factor, markedHeight(canvas, 40, erasing), tolerance);
                    assertEquals(factor * (1 + maxima[i]) / 2, markedHeight(canvas, 120, erasing), tolerance);
                    assertEquals(factor * maxima[i], markedHeight(canvas, 200, erasing), tolerance);
                }
            }
        });
    }

    private static double markedHeight(PageCanvas canvas, int x, boolean erasing) {
        double height = 0;
        for (int y = 0; y < 128; y++) {
            int pixel = canvas.page().getRGB(2 * x, y);
            height += 1 - (erasing ? pixel >>> 24 : pixel & 255) / 255.0;
        }
        return height / 2;
    }

    private static void selectTool(JRootPane root, String name) {
        EditorComponents.button(root, name).doClick();
    }

    private static BufferedImage painted(PageCanvas canvas) {
        canvas.dispatchEvent(new java.awt.event.MouseEvent(canvas, java.awt.event.MouseEvent.MOUSE_EXITED,
                0, 0, -1, -1, 0, false));
        BufferedImage image = new BufferedImage(canvas.getWidth(), canvas.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            canvas.paint(graphics);
        } finally {
            graphics.dispose();
        }
        return image;
    }
}
