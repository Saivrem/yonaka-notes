package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.*;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class DrawingToolsTest extends EditorTestBase {
    @Test
    void brushPreservesPressureEndingsThroughUndoAndTiff(@TempDir Path directory) throws Exception {
        JRootPane root = new JRootPane();
        SwingUtilities.invokeAndWait(() -> {
            installEditor(root);
            PageCanvas page = EditorComponents.find(root, PageCanvas.class);
            page.setSize(page.getPreferredSize());
            EditorComponents.button(root, "Ink brush").doClick();
            EditorComponents.button(root, "Blue").doClick();
            EditorComponents.find(root, JSlider.class).setValue(8);
            int blue = page.penColor().getRGB();
            page.beginStroke(new Point(10, 20), 0);
            page.continueStroke(new Point(30, 20), 1);
            page.endStroke(new Point(60, 20));
            assertEquals(blue, page.page().getRGB(120, 45));
            page.beginStroke(new Point(10, 40), 1);
            page.continueStroke(new Point(50, 40), 0);
            page.endStroke(new Point(60, 40));
            assertNotEquals(0, page.page().getRGB(120, 80));
            assertEquals(0, page.page().getRGB(120, 85));
            page.undo.actionPerformed(null);
            assertEquals(0, page.page().getRGB(120, 80));
            assertEquals(blue, page.page().getRGB(120, 45));
            page.redo.actionPerformed(null);
            page.dispatchEvent(new MouseEvent(page, MouseEvent.MOUSE_PRESSED, 0, 0, 10, 60, 1, false, MouseEvent.BUTTON1));
            page.dispatchEvent(new MouseEvent(page, MouseEvent.MOUSE_RELEASED, 0, 0, 60, 60, 1, false, MouseEvent.BUTTON1));
            for (int x : new int[]{30, 60, 90}) {
                assertEquals(blue, page.page().getRGB(x, 120));
                assertEquals(0, page.page().getRGB(x, 123));
            }
        });
        PageCanvas page = EditorComponents.find(root, PageCanvas.class);
        int[] expected = page.page().getRGB(0, 0, 140, 140, null, 0, 140);
        Path file = directory.resolve("brush.tif");
        try (Notebook notebook = page.getNotebook()) {
            NotebookDocuments.save(notebook, file, true);
        }
        try (Notebook reopened = TiffReader.open(file)) {
            assertArrayEquals(expected, reopened.getPage().getRGB(0, 0, 140, 140, null, 0, 140));
        }
    }

    @Test
    void highlightsWritingAndUndoesEachToolIndependently(@TempDir Path directory) throws Exception {
        JRootPane root = new JRootPane();
        SwingUtilities.invokeAndWait(() -> {
            installEditor(root);
            PageCanvas page = EditorComponents.find(root, PageCanvas.class);
            page.setSize(page.getPreferredSize());
            Point center = new Point(40, 40);
            page.beginStroke(center, 1);
            page.endStroke(center);
            EditorComponents.button(root, "Highlighter").doClick();
            assertEquals(25, page.opacity());
            assertEquals(50, page.getTool().getMaximumOpacity());
            assertEquals(Color.YELLOW, page.penColor());
            Point left = new Point(20, 40);
            Point right = new Point(60, 40);
            page.beginStroke(left, 0);
            page.continueStroke(right, 1);
            page.endStroke(left);
            assertEquals(0xff404000, page.page().getRGB(80, 80));
            assertEquals(0x40ffff00, page.page().getRGB(60, 80));
            EditorComponents.button(root, "Pencil").doClick();
            assertEquals(100, page.opacity());
            page.setOpacity(70);
            EditorComponents.button(root, "Blue").doClick();
            Point pencil = new Point(20, 20);
            page.dispatchEvent(new MouseEvent(page, MouseEvent.MOUSE_PRESSED, 0, 0, 20, 20, 1, false, MouseEvent.BUTTON1));
            page.dispatchEvent(new MouseEvent(page, MouseEvent.MOUSE_RELEASED, 0, 0, 20, 20, 1, false, MouseEvent.BUTTON1));
            int mouseDot = page.page().getRGB(40, 40);
            JMenu edit = root.getJMenuBar().getMenu(1);
            edit.getItem(0).doClick();
            page.beginStroke(pencil, 0.5);
            page.endStroke(pencil);
            assertEquals(mouseDot, page.page().getRGB(40, 40));
            edit.getItem(0).doClick();
            assertEquals(0, page.page().getRGB(40, 40));
            assertEquals(0xff404000, page.page().getRGB(80, 80));
            edit.getItem(0).doClick();
            assertEquals(Color.BLACK.getRGB(), page.page().getRGB(80, 80));
            assertEquals(0, page.page().getRGB(60, 80));
            edit.getItem(1).doClick();
            edit.getItem(1).doClick();
            EditorComponents.button(root, "Highlighter").doClick();
            assertEquals(25, page.opacity());
            assertEquals(Color.YELLOW, page.penColor());
            EditorComponents.button(root, "Pencil").doClick();
            assertEquals(70, page.opacity());
            assertEquals(new Color(65, 102, 151), page.penColor());
        });
        PageCanvas page = EditorComponents.find(root, PageCanvas.class);
        Path file = directory.resolve("tools.tif");
        int pencil = page.page().getRGB(40, 40);
        assertNotEquals(0, pencil);
        NotebookDocuments.save(page.getNotebook(), file, true);
        BufferedImage composite = ImageIO.read(file.toFile());
        assertEquals(0xffffffbf, composite.getRGB(60, 80));
        assertEquals(0xff404000, composite.getRGB(80, 80));
        try (Notebook reopened = TiffReader.open(file)) {
            assertEquals(pencil, reopened.getPage().getRGB(40, 40));
            assertEquals(0x40ffff00, reopened.getPage().getRGB(60, 80));
        }
    }
}
