package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import javax.swing.*;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InkSelectionTest extends EditorTestBase {
    @Test
    void toolbarSelectionPreviewsCancelsAndCommitsThroughCanvas() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            installEditor(root);
            PageCanvas page = EditorComponents.find(root, PageCanvas.class);
            page.setSize(page.getPreferredSize());
            for (int y = 30; y < 40; y++) {
                for (int x = 30; x < 40; x++) {
                    page.page().setRGB(x, y, Color.RED.getRGB());
                }
            }
            EditorComponents.button(root, "Selection").doClick();
            drag(page, new Point(10, 10), new Point(25, 25));
            assertFalse(page.getNotebook().isModified());
            Point inside = new Point(17, 17);
            Point shifted = new Point(37, 17);
            page.beginStroke(inside, 1);
            page.continueStroke(shifted, 1);
            assertEquals(Color.RED.getRGB(), page.page().getRGB(34, 34));
            BufferedImage preview = paint(page);
            assertEquals(Color.WHITE.getRGB(), preview.getRGB(17, 17));
            assertEquals(Color.RED.getRGB(), preview.getRGB(37, 17));
            Object binding = page.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke("ESCAPE"));
            page.getActionMap().get(binding).actionPerformed(null);
            page.endStroke(shifted);
            assertFalse(page.getNotebook().isModified());
            assertEquals(Color.RED.getRGB(), paint(page).getRGB(17, 17));
            drag(page, inside, shifted);
            assertEquals(Color.RED.getRGB(), page.page().getRGB(74, 34));
            root.getJMenuBar().getMenu(1).getItem(0).doClick();
            assertFalse(page.getNotebook().isModified());
            assertEquals(Color.RED.getRGB(), page.page().getRGB(34, 34));
            assertEquals(0, page.page().getRGB(74, 34));
        });
    }

    private static void drag(PageCanvas page, Point from, Point to) {
        page.beginStroke(from, 1);
        page.continueStroke(to, 1);
        page.endStroke(to);
    }

    private static BufferedImage paint(PageCanvas page) {
        BufferedImage image = new BufferedImage(page.getWidth(), page.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            page.paint(graphics);
        } finally {
            graphics.dispose();
        }
        return image;
    }
}
