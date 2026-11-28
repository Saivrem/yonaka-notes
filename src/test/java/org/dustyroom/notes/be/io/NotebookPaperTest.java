package org.dustyroom.notes.be.io;

import java.awt.Color;
import java.awt.Point;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.be.utils.RasterImages;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class NotebookPaperTest {
    @TempDir Path directory;

    @Test
    void erasingOnImportedSixteenBitGrayPreservesOtherSamples() throws Exception {
        java.awt.image.BufferedImage source = new java.awt.image.BufferedImage(12, 12,
                java.awt.image.BufferedImage.TYPE_USHORT_GRAY);
        source.getRaster().setSample(1, 1, 0, 12345);
        Path file = directory.resolve("gray.tif");
        ImageIO.write(source, "TIFF", file.toFile());
        try (Notebook notebook = TiffReader.open(file)) {
            Point erased = new Point(5, 5);
            notebook.erase(erased, erased, 3);
            TiffWriter.save(notebook, file);
        }
        try (Notebook reopened = TiffReader.open(file)) {
            assertEquals(12345, reopened.page().getRaster().getSample(1, 1, 0));
            assertEquals(65535, reopened.page().getRaster().getSample(1, 1, 1));
            assertEquals(0, reopened.page().getRaster().getSample(5, 5, 1));
        }
    }

    @Test
    void renameHashImportThenSaveAsKeepsIndependentPaperAndPortableInk() throws Exception {
        Path file = directory.resolve("source.tif");
        Path renamed = directory.resolve("renamed.tif");
        Path copy = directory.resolve("copy.tif");
        Path database = directory.resolve("config/settings.sqlite3");
        ImageIO.write(RasterImages.filled(60, 40, Color.BLUE), "TIFF", file.toFile());
        byte[] original = Files.readAllBytes(file);
        PaperStore papers = new PaperStore(database);
        UUID originalId;
        try (Notebook imported = TiffReader.open(file, papers)) {
            originalId = imported.id();
            papers.set(originalId, 0, Paper.GRID);
            assertFalse(imported.isModified());
        }
        Files.move(file, renamed);
        assertArrayEquals(original, Files.readAllBytes(renamed));
        PaperStore reopened = new PaperStore(database);
        try (Notebook notebook = TiffReader.open(renamed, reopened)) {
            assertEquals(originalId, notebook.id());
            assertEquals(Paper.GRID, notebook.paper(0));
            Point mark = new Point(12, 12);
            notebook.erase(mark, mark, 3);
            notebook.append();
            papers.set(originalId, 1, Paper.DOTS);
            notebook.draw(mark, mark, 5);
            notebook.append();
            papers.set(originalId, 2, Paper.RULED);
            notebook.select(0);
            assertEquals(0, notebook.page().getRGB(12, 12));
            assertEquals(Color.BLUE.getRGB(), notebook.page().getRGB(0, 0));
            NotebookDocuments.save(notebook, renamed, papers, false);
            assertEquals(originalId, TiffReader.open(renamed).id());
            assertThrows(java.io.IOException.class, () ->
                    NotebookDocuments.save(notebook, directory.resolve("missing/file.tif"), papers, true));
            assertEquals(originalId, notebook.id());
            NotebookDocuments.save(notebook, copy, papers, true);
            assertNotEquals(originalId, notebook.id());
            assertEquals(papers.load(originalId), papers.load(notebook.id()));
            papers.set(notebook.id(), 0, Paper.PLAIN);
        }
        try (Notebook notebook = TiffReader.open(copy, reopened)) {
            assertEquals(3, notebook.pageCount());
            assertEquals(Paper.PLAIN, notebook.paper(0));
            assertEquals(Color.BLUE.getRGB(), notebook.page().getRGB(0, 0));
            assertEquals(0, notebook.page().getRGB(12, 12));
            notebook.select(1);
            assertEquals(Paper.DOTS, notebook.paper(1));
            assertEquals(0, notebook.page().getRGB(0, 0));
            assertEquals(Color.BLACK.getRGB(), notebook.page().getRGB(12, 12));
            notebook.select(2);
            assertEquals(Paper.RULED, notebook.paper(2));
            assertEquals(0, notebook.page().getRGB(0, 0));
        }
        assertEquals(Map.of(0, Paper.GRID, 1, Paper.DOTS, 2, Paper.RULED), reopened.load(originalId).overrides());
    }
}
