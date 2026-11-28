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
                EditorComponents.find(root, JComboBox.class).setSelectedItem(preset);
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
                canvas.beginStroke(point, 0);
                canvas.endStroke(point);
                assertEquals(0, canvas.page().getRGB(26, 24));
                assertEquals(before.getRGB(24, 24), painted(canvas).getRGB(24, 24));
            });
        }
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
