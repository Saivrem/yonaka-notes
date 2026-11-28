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
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PaperToolsTest {
    @Test
    void toolbarPersistsPaperAndEraserRevealsTheUnchangedPattern() throws Exception {
        JRootPane root = new JRootPane();
        for (Paper preset : new Paper[]{Paper.GRID, Paper.DOTS, Paper.RULED, Paper.PLAIN}) {
            CountDownLatch changed = new CountDownLatch(1);
            SwingUtilities.invokeAndWait(() -> {
                if (root.getJMenuBar() == null) {
                    NotebookWindow.installEditor(root);
                }
                PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
                canvas.setSize(canvas.getPreferredSize());
                canvas.addPropertyChangeListener("page", event -> changed.countDown());
                PenToolbar toolbar = EditorComponents.find(root, PenToolbar.class);
                JPanel tools = (JPanel) ((java.awt.BorderLayout) toolbar.getLayout()).getLayoutComponent(java.awt.BorderLayout.SOUTH);
                for (Component control : tools.getComponents()) {
                    if (control instanceof JLabel label && "Paper".equals(label.getText())) {
                        ((JComboBox<?>) label.getLabelFor()).setSelectedItem(preset);
                    }
                }
            });
            assertTrue(changed.await(5, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> {
                PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
                assertEquals(preset, canvas.notebook().paper(0));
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
                assertEquals(0, canvas.page().getRGB(26, 24));
                assertEquals(before.getRGB(24, 24), painted(canvas).getRGB(24, 24));
            });
        }
    }

    @Test
    void allSizesTaperPenAndEraserAcrossOneGesture() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            NotebookWindow.installEditor(root);
            PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
            canvas.setSize(canvas.getPreferredSize());
            JComboBox<?> size = EditorComponents.find(root, JComboBox.class);
            int[] maxima = {3, 8, 16};
            for (int i = 0; i < maxima.length; i++) {
                size.setSelectedIndex(i);
                for (boolean erasing : new boolean[]{false, true}) {
                    Graphics2D ink = canvas.page().createGraphics();
                    try {
                        ink.setColor(erasing ? Color.BLACK : Color.WHITE);
                        ink.fillRect(0, 0, 240, 64);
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
                    int mark = erasing ? 0 : Color.BLACK.getRGB();
                    assertEquals(1, markedHeight(canvas, 40, mark));
                    int middle = markedHeight(canvas, 120, mark);
                    assertTrue(Math.abs(middle - (1 + maxima[i]) / 2.0) <= 0.5);
                    assertEquals(maxima[i], markedHeight(canvas, 200, mark));
                }
            }
        });
    }

    private static int markedHeight(PageCanvas canvas, int x, int mark) {
        int height = 0;
        for (int y = 0; y < 64; y++) {
            if (canvas.page().getRGB(x, y) == mark) {
                height++;
            }
        }
        return height;
    }

    private static void selectTool(JRootPane root, String name) {
        PenToolbar toolbar = EditorComponents.find(root, PenToolbar.class);
        JPanel tools = EditorComponents.find(toolbar, JPanel.class);
        for (Component component : tools.getComponents()) {
            if (component instanceof JToggleButton button && name.equals(button.getToolTipText())) {
                button.doClick();
                return;
            }
        }
        fail("Missing tool " + name);
    }

    private static BufferedImage painted(PageCanvas canvas) {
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
