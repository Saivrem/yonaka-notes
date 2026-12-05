package org.dustyroom.notes.be.io;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.plugins.tiff.BaselineTIFFTagSet;
import javax.imageio.plugins.tiff.TIFFDirectory;
import javax.imageio.plugins.tiff.TIFFField;
import javax.imageio.plugins.tiff.TIFFTag;
import javax.imageio.stream.FileImageOutputStream;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.PrintResolution;
import org.dustyroom.notes.be.models.SheetSize;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class PrintSizeTest {
    @Test
    void physicalDimensionsRoundToPixelsBeforeAllocation() {
        assertEquals(new SheetSize(2480, 3508, 300), SheetSize.millimetres(210, 297, 300));
        assertEquals(new SheetSize(2550, 3300, 300), SheetSize.millimetres(215.9, 279.4, 300));
        assertThrows(IllegalArgumentException.class, () -> SheetSize.millimetres(0.001, 10, 72));
        assertThrows(IllegalArgumentException.class, () -> SheetSize.millimetres(10, 10, 0));
        assertThrows(IllegalArgumentException.class, () -> SheetSize.millimetres(210, 297, 2400));
        assertThrows(IllegalArgumentException.class, () -> SheetSize.millimetres(Double.POSITIVE_INFINITY, 20, 300));
    }

    @Test
    void preservesImportedCentimetresAndIndependentPageResolutions(@TempDir Path directory) throws Exception {
        Path source = directory.resolve("centimetres.tif");
        BufferedImage image = new BufferedImage(32, 48, BufferedImage.TYPE_BYTE_GRAY);
        ImageWriter writer = ImageIO.getImageWritersByFormatName("TIFF").next();
        try (FileImageOutputStream output = new FileImageOutputStream(source.toFile())) {
            writer.setOutput(output);
            TIFFDirectory tags = TIFFDirectory.createFromMetadata(writer.getDefaultImageMetadata(
                    ImageTypeSpecifier.createFromRenderedImage(image), writer.getDefaultWriteParam()));
            BaselineTIFFTagSet baseline = BaselineTIFFTagSet.getInstance();
            tags.addTIFFField(new TIFFField(baseline.getTag(282), TIFFTag.TIFF_RATIONAL, 1, new long[][]{{237, 2}}));
            tags.addTIFFField(new TIFFField(baseline.getTag(283), TIFFTag.TIFF_RATIONAL, 1, new long[][]{{355, 3}}));
            tags.addTIFFField(new TIFFField(baseline.getTag(296), 3));
            writer.write(new IIOImage(image, null, tags.getAsMetadata()));
        } finally {
            writer.dispose();
        }
        Path target = directory.resolve("notebook.tif");
        PrintResolution imported = new PrintResolution(237, 2, 355, 3, 3);
        try (Notebook notebook = TiffReader.open(source)) {
            assertEquals(imported, notebook.resolution(0));
            notebook.appendWithSamePaper();
            assertEquals(32, notebook.getPage().getWidth());
            assertEquals(48, notebook.getPage().getHeight());
            notebook.append(SheetSize.millimetres(25.4, 50.8, 150));
            NotebookDocuments.save(notebook, target, true);
        }
        try (Notebook reopened = TiffReader.open(target)) {
            assertEquals(imported, reopened.resolution(0));
            assertEquals(imported, reopened.resolution(1));
            assertEquals(PrintResolution.dpi(150), reopened.resolution(2));
            reopened.select(2);
            assertEquals(150, reopened.getPage().getWidth());
            assertEquals(300, reopened.getPage().getHeight());
        }
    }
}
