package org.dustyroom.notes.be.io;

import java.awt.Color;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.InkPen;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class InkColorTest {
    @Test
    void comparesCoverageAcrossSamplesAndSeparateGestures(@TempDir Path folder) throws Exception {
        Point from = new Point(4, 10);
        Point to = new Point(20, 10);
        Color red = new Color(255, 0, 0, 128);
        Path file = folder.resolve("color.tif");
        try (Notebook notebook = Notebook.blank(16, 16)) {
            InkPen pen = new InkPen(red);
            notebook.beginGesture();
            notebook.stroke(pen, from, to, 4, 4);
            notebook.stroke(pen, to, from, 4, 4);
            notebook.finishGesture();
            assertEquals(red.getRGB(), notebook.page().getRGB(10, 10));
            notebook.stroke(new InkPen(new Color(0, 0, 255, 128)), to, to, 4, 4);
            assertEquals(0xc05500aa, notebook.page().getRGB(20, 10));
            notebook.undo();
            assertEquals(red.getRGB(), notebook.page().getRGB(20, 10));
            notebook.redo();
            NotebookDocuments.save(notebook, file, true);
        }
        BufferedImage composite = ImageIO.read(file.toFile());
        assertEquals(0xffff7f7f, composite.getRGB(10, 10));
        try (Notebook reopened = TiffReader.open(file)) {
            assertEquals(red.getRGB(), reopened.page().getRGB(10, 10));
            assertEquals(0xc05500aa, reopened.page().getRGB(20, 10));
        }
    }

    @Test
    void addsColorToGrayTiffWithoutRoundingUntouchedSamples(@TempDir Path folder) throws Exception {
        Path file = folder.resolve("gray.tif");
        BufferedImage gray = new BufferedImage(48, 32, BufferedImage.TYPE_USHORT_GRAY);
        gray.getRaster().setSample(0, 0, 0, 12345);
        ImageIO.write(gray, "TIFF", file.toFile());
        Color color = new Color(25, 100, 210);
        Point dot = new Point(8, 8);
        try (Notebook notebook = TiffReader.open(file)) {
            notebook.draw(new Point(0, 0), new Point(0, 0), 4);
            notebook.stroke(new InkPen(color), dot, dot, 4, 4);
            assertEquals(color.getRGB(), notebook.page().getRGB(8, 8));
            notebook.undo();
            notebook.undo();
            for (int channel = 0; channel < 3; channel++) {
                assertEquals(12345, notebook.page().getRaster().getSample(0, 0, channel));
            }
            notebook.stroke(new InkPen(color), dot, dot, 4, 4);
            notebook.append();
            notebook.append();
            assertNull(notebook.cachedPage(0));
            notebook.select(0);
            assertEquals(color.getRGB(), notebook.page().getRGB(8, 8));
            NotebookDocuments.save(notebook, file, false);
        }
        try (Notebook reopened = TiffReader.open(file)) {
            assertEquals(color.getRGB(), reopened.page().getRGB(8, 8));
            assertEquals(12345, reopened.page().getRaster().getSample(0, 0, 1));
        }
    }
}
