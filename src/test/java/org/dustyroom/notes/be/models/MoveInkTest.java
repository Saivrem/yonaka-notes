package org.dustyroom.notes.be.models;

import java.awt.Color;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class MoveInkTest {
    @Test
    void overlapBlendsWithoutTouchingPaperAndClippingIsOneEdit(@TempDir Path directory) throws Exception {
        BufferedImage ink = new BufferedImage(10, 5, BufferedImage.TYPE_INT_ARGB);
        ink.setRGB(1, 2, Color.RED.getRGB());
        ink.setRGB(2, 2, 0x800000ff);
        ink.setRGB(4, 2, Color.RED.getRGB());
        ink.setRGB(5, 2, Color.GREEN.getRGB());
        try (Notebook notebook = new Notebook(ink)) {
            BufferedImage paper = new BufferedImage(10, 5, BufferedImage.TYPE_INT_RGB);
            paper.setRGB(1, 2, Color.WHITE.getRGB());
            notebook.setImagePaper(paper);
            Path file = directory.resolve("move.tif");
            NotebookDocuments.save(notebook, file, true);
            int[] original = pixels(notebook.page());
            notebook.moveInk(new Rectangle(1, 2, 3, 1), 2, 0);
            assertEquals(0, ink.getRGB(1, 2));
            assertEquals(Color.RED.getRGB(), ink.getRGB(3, 2));
            assertEquals(0xff7f0080, ink.getRGB(4, 2));
            assertEquals(Color.GREEN.getRGB(), ink.getRGB(5, 2));
            assertEquals(Color.WHITE.getRGB(), paper.getRGB(1, 2));
            int[] moved = pixels(ink);
            notebook.undo();
            assertArrayEquals(original, pixels(ink));
            assertFalse(notebook.isModified());
            notebook.redo();
            assertArrayEquals(moved, pixels(ink));
            notebook.moveInk(new Rectangle(3, 2, 3, 1), 6, 0);
            assertEquals(Color.RED.getRGB(), ink.getRGB(9, 2));
            assertEquals(0, ink.getRGB(4, 2));
            notebook.undo();
            assertArrayEquals(moved, pixels(ink));
            notebook.redo();
            NotebookDocuments.save(notebook, file, false);
            try (Notebook reopened = TiffReader.open(file)) {
                assertArrayEquals(pixels(ink), pixels(reopened.page()));
                assertEquals(Color.WHITE.getRGB(), reopened.readBackground(0).getRGB(1, 2));
            }
        }
    }

    @Test
    void restoresOpaqueSixteenBitInkInOneStep() throws Exception {
        BufferedImage gray = new BufferedImage(5, 3, BufferedImage.TYPE_USHORT_GRAY);
        gray.getRaster().setSample(1, 1, 0, 12345);
        try (Notebook notebook = new Notebook(gray)) {
            notebook.moveInk(new Rectangle(1, 1, 1, 1), 2, 0);
            assertEquals(0, notebook.page().getRaster().getSample(1, 1, 1));
            assertEquals(12345, notebook.page().getRaster().getSample(3, 1, 0));
            notebook.undo();
            assertEquals(12345, notebook.page().getRaster().getSample(1, 1, 0));
            assertEquals(65535, notebook.page().getRaster().getSample(1, 1, 1));
            assertFalse(notebook.canUndo());
        }
    }

    @Test
    void ignoresEmptyAndStationarySelectionsAndRestoresFullyClippedInk() throws Exception {
        try (Notebook notebook = Notebook.blank(10, 10)) {
            Rectangle source = new Rectangle(2, 2, 4, 4);
            notebook.moveInk(source, 4, 0);
            notebook.page().setRGB(2, 2, Color.BLUE.getRGB());
            notebook.moveInk(source, 0, 0);
            assertFalse(notebook.isModified());
            notebook.moveInk(source, -20, -20);
            assertEquals(0, notebook.page().getRGB(2, 2));
            notebook.undo();
            assertEquals(Color.BLUE.getRGB(), notebook.page().getRGB(2, 2));
            assertFalse(notebook.isModified());
        }
    }

    @Test
    void aMoveLargerThanTheHistoryBudgetCanStillBeUndoneAndRedone() throws Exception {
        BufferedImage image = new BufferedImage(2048, 2080, BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.BLUE);
            graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
        } finally {
            graphics.dispose();
        }
        try (Notebook notebook = new Notebook(image)) {
            notebook.moveInk(image.getRaster().getBounds(), 0, -image.getHeight());
            assertTrue((long) image.getWidth() * image.getHeight() * 8 > Notebook.INK_EDIT_LIMIT);
            assertEquals(0, image.getRGB(2047, 2079));
            notebook.undo();
            assertEquals(Color.BLUE.getRGB(), image.getRGB(2047, 2079));
            assertFalse(notebook.isModified());
            notebook.redo();
            assertEquals(0, image.getRGB(0, 0));
        }
    }

    private static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }
}
