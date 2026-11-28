package org.dustyroom.notes.be.io;

import org.dustyroom.notes.be.models.Notebook;
import java.awt.Color;
import java.awt.Point;
import java.awt.image.IndexColorModel;
import org.dustyroom.notes.be.services.InkPen;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriter;
import javax.imageio.stream.FileImageOutputStream;
import org.dustyroom.notes.be.utils.RasterImages;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class TiffReaderTest {
    @TempDir
    Path directory;

    @Test
    void opensOnTheFirstPageAndRetainsOriginalPageDimensions() throws IOException {
        Path file = directory.resolve("two-pages.tiff");
        ImageWriter writer = ImageIO.getImageWritersByFormatName("TIFF").next();
        try (FileImageOutputStream output = new FileImageOutputStream(file.toFile())) {
            writer.setOutput(output);
            writer.prepareWriteSequence(null);
            writer.writeToSequence(new IIOImage(RasterImages.filled(5, 2, Color.RED), null, null), null);
            writer.writeToSequence(new IIOImage(RasterImages.filled(2, 7, Color.BLUE), null, null), null);
            writer.endWriteSequence();
        } finally {
            writer.dispose();
        }

        BufferedImage page = TiffReader.open(file).page();
        assertEquals(5, page.getWidth());
        assertEquals(2, page.getHeight());
        assertEquals(Color.RED.getRGB(), page.getRGB(4, 1));

        byte[] original = Files.readAllBytes(file);
        assertThrows(IOException.class, () -> TiffWriter.save(page, file));
        assertArrayEquals(original, Files.readAllBytes(file));

        try (Notebook notebook = TiffReader.open(file)) {
            assertEquals(2, notebook.pageCount());
            notebook.select(1);
            assertEquals(Color.BLUE.getRGB(), notebook.page().getRGB(1, 6));
        }

    }

    @Test
    void acceptsBlackInkOnPagesWithNoBlackPaletteEntry() throws IOException {
        byte[] bright = {(byte) 255, (byte) 255};
        byte[] channel = {0, (byte) 255};
        IndexColorModel palette = new IndexColorModel(1, 2, bright, channel, channel);
        BufferedImage indexed = new BufferedImage(6, 3, BufferedImage.TYPE_BYTE_BINARY, palette);
        Path file = directory.resolve("indexed.tif");
        assertTrue(ImageIO.write(indexed, "TIFF", file.toFile()));

        BufferedImage page = TiffReader.open(file).page();
        InkPen.draw(page, new Point(1, 1), new Point(4, 1), InkPen.DEFAULT_WIDTH);
        assertEquals(Color.BLACK.getRGB(), page.getRGB(2, 1));
        assertEquals(Color.RED.getRGB(), page.getRGB(0, 0));
    }

    @Test
    void rejectsMissingTruncatedAndDisguisedFiles() throws IOException {
        Path file = directory.resolve("invalid.tif");
        assertThrows(IOException.class, () -> TiffReader.open(file));
        Files.write(file, new byte[]{73, 73, 42, 0});
        assertThrows(IOException.class, () -> TiffReader.open(file));
        ImageIO.write(RasterImages.filled(2, 2, Color.RED), "PNG", file.toFile());
        assertThrows(IOException.class, () -> TiffReader.open(file));
    }
}
