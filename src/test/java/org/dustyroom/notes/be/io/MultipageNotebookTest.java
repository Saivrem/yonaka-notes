package org.dustyroom.notes.be.io;

import java.awt.Color;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriter;
import javax.imageio.stream.FileImageOutputStream;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.utils.RasterImages;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class MultipageNotebookTest {
    @TempDir Path directory;

    @Test
    void evictsEditedRastersAndSavesAllPagesInOrder() throws IOException {
        Path file = directory.resolve("original.tif");
        writeFixture(file);
        byte[] before = Files.readAllBytes(file);
        Point mark = new Point(2, 3);
        try (Notebook notebook = TiffReader.open(file)) {
            assertEquals(3, notebook.pageCount());
            notebook.select(1);
            notebook.draw(mark, mark, 2);
            notebook.append();
            assertEquals(3, notebook.currentIndex());
            assertEquals(62, notebook.getPage().getWidth());
            assertEquals(42, notebook.getPage().getHeight());
            assertEquals(0, notebook.getPage().getRGB(2, 3));
            Path staged = notebook.storedPage(1).getFile();
            assertNotEquals(file, staged);
            assertTrue(Files.exists(staged));
            notebook.select(1);
            assertEquals(Color.BLACK.getRGB(), notebook.getPage().getRGB(2, 3));
            assertArrayEquals(before, Files.readAllBytes(file));
            assertThrows(IOException.class, () -> TiffWriter.save(notebook, directory.resolve("missing/out.tif")));
            assertTrue(notebook.isModified());
            assertTrue(Files.exists(staged));
            TiffWriter.save(notebook, file);
            notebook.savedTo(file);
            assertFalse(Files.exists(staged));
            assertFalse(notebook.isModified());
        }
        try (Notebook saved = TiffReader.open(file)) {
            assertEquals(4, saved.pageCount());
            for (int i = 0; i < 3; i++) {
                saved.select(i);
                assertEquals(30 + i, saved.getPage().getWidth());
                assertEquals(20 + i, saved.getPage().getHeight());
                assertEquals(new Color(20 + i, 80, 100).getRGB(), saved.getPage().getRGB(0, 0));
            }
            saved.select(1);
            assertEquals(Color.BLACK.getRGB(), saved.getPage().getRGB(2, 3));
            saved.select(3);
            assertEquals(2, saved.density(3));
            assertEquals(1, saved.density(1));
            saved.append();
            assertEquals(62, saved.getPage().getWidth());
            saved.select(3);
            assertEquals(0, saved.getPage().getRGB(2, 3));
        }
    }

    @Test
    void failedLoadKeepsActiveInkAndCloseReleasesTemporaryPages() throws IOException {
        Path file = directory.resolve("source.tif");
        writeFixture(file);
        Path staged;
        try (Notebook notebook = TiffReader.open(file)) {
            Point mark = new Point(1, 1);
            notebook.draw(mark, mark, 2);
            notebook.select(2);
            staged = notebook.storedPage(0).getFile();
            assertTrue(Files.exists(staged));
            Files.delete(file);
            notebook.select(0);
            assertEquals(Color.BLACK.getRGB(), notebook.getPage().getRGB(1, 1));
            assertThrows(IOException.class, () -> notebook.select(2));
            assertEquals(0, notebook.currentIndex());
            assertTrue(notebook.isModified());
        }
        assertFalse(Files.exists(staged));
    }

    private static void writeFixture(Path file) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("TIFF").next();
        try (FileImageOutputStream out = new FileImageOutputStream(file.toFile())) {
            writer.setOutput(out);
            writer.prepareWriteSequence(null);
            for (int i = 0; i < 3; i++) {
                BufferedImage image = RasterImages.filled(30 + i, 20 + i, new Color(20 + i, 80, 100));
                writer.writeToSequence(new IIOImage(image, null, null), null);
            }
            writer.endWriteSequence();
        } finally {
            writer.dispose();
        }
    }
}
