package org.dustyroom.notes.be.io;

import java.awt.Color;
import java.awt.Point;
import java.nio.file.Files;
import java.nio.file.Path;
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
            assertEquals(12345, reopened.getPage().getRaster().getSample(1, 1, 0));
            assertEquals(65535, reopened.getPage().getRaster().getSample(1, 1, 1));
            assertEquals(0, reopened.getPage().getRaster().getSample(5, 5, 1));
        }
    }

    @Test
    void paperOnlyChangesNeedSavingAndSurviveEviction(@TempDir Path clean) throws Exception {
        Path target = clean.resolve("notebook.tif");
        try (Notebook notebook = org.dustyroom.notes.be.services.NotebookFactory.createBlank()) {
            NotebookDocuments.save(notebook, target, false);
            assertFalse(notebook.isModified());
            notebook.applyPaper(Paper.DOTS);
            assertTrue(notebook.isModified());
            notebook.append();
            notebook.append();
            NotebookDocuments.save(notebook, target, false);
            notebook.select(0);
            notebook.setPaper(0, Paper.GRID);
            assertTrue(notebook.isModified());
            notebook.select(2);
            NotebookDocuments.save(notebook, target, false);
        }
        try (Notebook reopened = TiffReader.open(target)) {
            assertEquals(Paper.DOTS, reopened.getDefaultPaper());
            assertEquals(Paper.GRID, reopened.paper(0));
            int guide = reopened.cachedBackground(0).getRGB(48, 26);
            assertNotEquals(Color.WHITE.getRGB(), guide);
            reopened.select(2);
            reopened.select(0);
            assertEquals(guide, reopened.cachedBackground(0).getRGB(48, 26));
            assertEquals(0, reopened.getPage().getRGB(48, 26));
            assertFalse(reopened.isModified());
        }
    }

    @Test
    void renameHashImportThenSaveAsKeepsIndependentPaperAndPortableInk() throws Exception {
        Path file = directory.resolve("source.tif");
        Path renamed = directory.resolve("renamed.tif");
        int edge;
        Path copy = directory.resolve("copy.tif");
        Path database = directory.resolve("config/settings.sqlite3");
        ImageIO.write(RasterImages.filled(60, 40, Color.BLUE), "TIFF", file.toFile());
        byte[] original = Files.readAllBytes(file);
        PaperStore legacy = new PaperStore(database);
        String hash = java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest(original));
        UUID originalId = legacy.identify(hash);
        legacy.set(originalId, 0, Paper.GRID);
        Files.move(file, renamed);
        try (Notebook notebook = TiffReader.open(renamed, legacy)) {
            assertArrayEquals(original, Files.readAllBytes(renamed));
            assertEquals(originalId, notebook.getId());
            assertEquals(Paper.GRID, notebook.paper(0));
            notebook.append();
            notebook.applyPaper(Paper.RULED);
            notebook.setPaper(1, Paper.GRID);
            Point mark = new Point(48, 48);
            notebook.draw(mark, mark, 5);
            edge = notebook.getPage().getRGB(50, 49);
            assertTrue((edge >>> 24) > 0 && (edge >>> 24) < 255);
            notebook.append();
            NotebookDocuments.save(notebook, renamed, false);
            assertEquals(originalId, notebook.getId());
            assertThrows(java.io.IOException.class, () ->
                    NotebookDocuments.save(notebook, directory.resolve("missing/file.tif"), true));
            assertEquals(originalId, notebook.getId());
            NotebookDocuments.save(notebook, copy, true);
            assertNotEquals(originalId, notebook.getId());
        }
        Path missing = directory.resolve("no-database/config.sqlite3");
        for (Path saved : java.util.List.of(renamed, copy)) {
            try (Notebook notebook = TiffReader.open(saved, new PaperStore(missing))) {
                assertEquals(3, notebook.pageCount());
                assertEquals(Paper.RULED, notebook.getDefaultPaper());
                notebook.select(1);
                assertEquals(Paper.GRID, notebook.paper(1));
                int guide = notebook.cachedBackground(1).getRGB(48, 48);
                assertNotEquals(Color.WHITE.getRGB(), guide);
                assertEquals(Color.BLACK.getRGB(), notebook.getPage().getRGB(48, 48));
                assertEquals(edge, notebook.getPage().getRGB(50, 49));
                Point mark = new Point(48, 48);
                notebook.erase(mark, mark, 9);
                assertEquals(0, notebook.getPage().getRGB(48, 48));
                assertEquals(guide, notebook.cachedBackground(1).getRGB(48, 48));
                notebook.append();
                assertEquals(Paper.RULED, notebook.paper(3));
                NotebookDocuments.save(notebook, saved, false);
                try (javax.imageio.stream.ImageInputStream stream = ImageIO.createImageInputStream(saved.toFile())) {
                    javax.imageio.ImageReader viewer = ImageIO.getImageReaders(stream).next();
                    try {
                        viewer.setInput(stream);
                        assertEquals(4, viewer.getNumImages(true));
                        assertEquals(guide, viewer.read(1).getRGB(48, 48));
                        assertEquals(Color.WHITE.getRGB(), viewer.read(3).getRGB(5, 5));
                    } finally {
                        viewer.dispose();
                    }
                }
            }
        }
        assertFalse(Files.exists(missing));
    }
}
