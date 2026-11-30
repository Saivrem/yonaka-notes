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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class DrawingToolsTest {
    @Test
    void highlightsWritingAndUndoesEachToolIndependently(@TempDir Path directory) throws Exception {
        JRootPane root = new JRootPane();
        SwingUtilities.invokeAndWait(() -> {
            NotebookWindow.installEditor(root);
            PageCanvas page = EditorComponents.find(root, PageCanvas.class);
            page.setSize(page.getPreferredSize());
            Point center = new Point(40, 40);
            page.beginStroke(center, 1);
            page.endStroke(center);
            InkColorControlsTest.button(root, "Highlighter").doClick();
            assertEquals(25, page.opacity());
            assertEquals(50, page.tool().maximumOpacity);
            assertEquals(Color.YELLOW, page.penColor());
            Point left = new Point(20, 40);
            Point right = new Point(60, 40);
            page.beginStroke(left, 0);
            page.continueStroke(right, 1);
            page.endStroke(left);
            assertEquals(0xff404000, page.page().getRGB(80, 80));
            assertEquals(0x40ffff00, page.page().getRGB(60, 80));
            InkColorControlsTest.button(root, "Pencil").doClick();
            assertEquals(100, page.opacity());
            page.setOpacity(70);
            InkColorControlsTest.button(root, "Blue").doClick();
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
            InkColorControlsTest.button(root, "Highlighter").doClick();
            assertEquals(25, page.opacity());
            assertEquals(Color.YELLOW, page.penColor());
            InkColorControlsTest.button(root, "Pencil").doClick();
            assertEquals(70, page.opacity());
            assertEquals(new Color(65, 102, 151), page.penColor());
        });
        PageCanvas page = EditorComponents.find(root, PageCanvas.class);
        Path file = directory.resolve("tools.tif");
        int pencil = page.page().getRGB(40, 40);
        assertNotEquals(0, pencil);
        NotebookDocuments.save(page.notebook(), file, true);
        BufferedImage composite = ImageIO.read(file.toFile());
        assertEquals(0xffffffbf, composite.getRGB(60, 80));
        assertEquals(0xff404000, composite.getRGB(80, 80));
        try (Notebook reopened = TiffReader.open(file)) {
            assertEquals(pencil, reopened.page().getRGB(40, 40));
            assertEquals(0x40ffff00, reopened.page().getRGB(60, 80));
        }
    }
}
