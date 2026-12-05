package org.dustyroom.notes.be.io;

import java.awt.Color;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.dustyroom.notes.be.models.ImagePlacement;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.be.utils.RasterImages;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class AdjustablePaperTest {
    @Test
    void undoRestoresReplacedImageAfterSaveAndPageDeletion(@TempDir Path directory) throws Exception {
        Path target = directory.resolve("notebook.tif");
        Path copy = directory.resolve("restored.tif");
        Point mark = new Point(5, 5);
        ImagePlacement placement = new ImagePlacement(3, -2, 150, 60);
        BufferedImage image = RasterImages.filled(8, 7, Color.BLUE);
        try (Notebook book = Notebook.blank(24, 20)) {
            book.applyPaper(Paper.GRID);
            book.append();
            book.fitImagePaper(image);
            book.adjustImage(image, placement);
            NotebookDocuments.save(book, target, false);
        }

        try (Notebook book = TiffReader.open(target)) {
            book.select(1);
            book.draw(mark, mark, 3);
            int ink = book.getPage().getRGB(5, 5);
            int[] rendered = book.readBackground(1).getRGB(0, 0, 48, 40, null, 0, 48);
            book.setPaper(1, Paper.PLAIN);
            NotebookDocuments.save(book, target, false);
            book.deletePage(1);
            book.undo();
            book.select(0);
            book.undo();
            assertEquals(1, book.currentIndex());
            assertEquals(Paper.GRID, book.paper(0));
            assertEquals(Paper.GRID, book.getDefaultPaper());
            assertEquals(Paper.IMAGE, book.paper(1));
            assertEquals(placement, book.placement(1));
            assertEquals(ink, book.getPage().getRGB(5, 5));
            assertArrayEquals(rendered, book.cachedBackground(1).getRGB(0, 0, 48, 40, null, 0, 48));
            NotebookDocuments.save(book, copy, true);
            book.undo();
            assertEquals(0, book.getPage().getRGB(5, 5));
            book.redo();
            assertFalse(book.isModified());
            book.redo();
            assertEquals(Paper.PLAIN, book.paper(1));
            assertTrue(book.isModified());
            book.setPaper(1, Paper.PLAIN);
            assertTrue(book.canRedo());
            book.setPaper(1, Paper.DOTS);
            assertFalse(book.canRedo());
        }

        Files.delete(target);
        try (Notebook reopened = TiffReader.open(copy)) {
            reopened.select(1);
            assertEquals(placement, reopened.placement(1));
            assertEquals(8, reopened.readOriginal(1).getWidth());
            assertEquals(Color.BLUE.getRGB(), reopened.readOriginal(1).getRGB(7, 6));
            assertEquals(Color.BLACK.getRGB(), reopened.getPage().getRGB(5, 5));
            assertFalse(reopened.canUndo());
        }
    }

    @Test
    void redoRestoresAReplacementImage(@TempDir Path directory) throws Exception {
        try (Notebook book = Notebook.blank(8, 8)) {
            book.fitImagePaper(RasterImages.filled(3, 4, Color.RED));
            book.fitImagePaper(RasterImages.filled(5, 6, Color.BLUE));
            ImagePlacement placement = new ImagePlacement(2, 1, 120, 70);
            book.adjustImage(book.readOriginal(0), placement);
            NotebookDocuments.save(book, directory.resolve("replacement.tif"), false);
            book.undo();
            assertEquals(Color.RED.getRGB(), book.readOriginal(0).getRGB(2, 3));
            book.redo();
            assertEquals(Color.BLUE.getRGB(), book.readOriginal(0).getRGB(4, 5));
            assertEquals(placement, book.placement(0));
            assertFalse(book.isModified());
        }
    }

    @Test
    void copiedImagePaperRemainsIndependentAfterEvictionAndReopening(@TempDir Path directory) throws Exception {
        Path target = directory.resolve("practice.tif");
        Point mark = new Point(3, 4);
        ImagePlacement placement = new ImagePlacement(5, -3, 150, 60);
        int[] expectedPaper;
        try (Notebook book = Notebook.blank(20, 15)) {
            book.fitImagePaper(RasterImages.filled(12, 8, Color.BLUE));
            book.adjustImage(book.readOriginal(0), placement);
            book.draw(mark, mark, 3);
            expectedPaper = book.readBackground(0).getRGB(0, 0, 40, 30, null, 0, 40);
            book.appendWithSamePaper();
            assertEquals(1, book.currentIndex());
            assertEquals(placement, book.placement(1));
            assertEquals(0, book.getPage().getRGB(3, 4));
            assertArrayEquals(expectedPaper, book.readBackground(1).getRGB(0, 0, 40, 30, null, 0, 40));
            book.select(0);
            book.fitImagePaper(RasterImages.filled(4, 5, Color.RED));
            book.append();
            book.append();
            NotebookDocuments.save(book, target, false);
        }
        try (Notebook book = TiffReader.open(target)) {
            book.select(1);
            assertEquals(placement, book.placement(1));
            BufferedImage original = book.readOriginal(1);
            assertEquals(12, original.getWidth());
            assertEquals(Color.BLUE.getRGB(), original.getRGB(0, 0));
            assertArrayEquals(expectedPaper, book.readBackground(1).getRGB(0, 0, 40, 30, null, 0, 40));
            book.adjustImage(original, ImagePlacement.FIT);
            book.select(0);
            assertEquals(Color.BLACK.getRGB(), book.getPage().getRGB(3, 4));
            assertEquals(Color.RED.getRGB(), book.readOriginal(0).getRGB(0, 0));
        }
    }

    @Test
    void copiesLegacyPlacementAtTheSameLogicalOffset() throws Exception {
        try (Notebook book = new Notebook(RasterImages.blank(15, 9))) {
            book.fitImagePaper(RasterImages.filled(15, 9, Color.BLUE));
            book.adjustImage(book.readOriginal(0), new ImagePlacement(2, 1, 100, 50));
            book.appendWithSamePaper();
            assertEquals(30, book.getPage().getWidth());
            assertEquals(18, book.getPage().getHeight());
            assertEquals(new ImagePlacement(4, 2, 100, 50), book.placement(1));
        }
    }

    @Test
    void restoresOriginalPixelsPlacementAndInkAfterEvictionAndSaveAs(@TempDir Path directory) throws Exception {
        Path target = directory.resolve("exercise.tif");
        Path copy = directory.resolve("copy.tif");
        BufferedImage original = RasterImages.blank(100, 40);
        original.setRGB(99, 39, Color.RED.getRGB());
        original.setRGB(0, 0, 0x80443322);
        ImagePlacement hidden = new ImagePlacement(-250, 80, 200, 0);
        Point mark = new Point(11, 17);
        try (Notebook book = Notebook.blank(25, 30)) {
            book.fitImagePaper(original);
            book.draw(mark, mark, 3);
            book.adjustImage(book.readOriginal(0), hidden);
            book.append();
            book.append();
            assertNull(book.cachedPage(0));
            NotebookDocuments.save(book, target, false);
            NotebookDocuments.save(book, copy, true);
        }
        Files.delete(target);
        BufferedImage composite = ImageIO.read(copy.toFile());
        assertEquals(Color.BLACK.getRGB(), composite.getRGB(11, 17));
        assertEquals(Color.WHITE.getRGB(), composite.getRGB(20, 20));
        try (Notebook book = TiffReader.open(copy)) {
            assertEquals(3, book.pageCount());
            assertEquals(hidden, book.placement(0));
            BufferedImage recovered = book.readOriginal(0);
            assertEquals(100, recovered.getWidth());
            assertEquals(40, recovered.getHeight());
            assertArrayEquals(original.getRGB(0, 0, 100, 40, null, 0, 100),
                    recovered.getRGB(0, 0, 100, 40, null, 0, 100));
            book.adjustImage(recovered, new ImagePlacement(-25, 0, 200, 100));
            assertEquals(Color.RED.getRGB(), book.cachedBackground(0).getRGB(49, 49));
            assertEquals(Color.BLACK.getRGB(), book.getPage().getRGB(11, 17));
            NotebookDocuments.save(book, copy, false);
            assertEquals(Color.RED.getRGB(), ImageIO.read(copy.toFile()).getRGB(49, 49));

            book.setPaper(0, Paper.GRID);
            NotebookDocuments.save(book, copy, false);
            assertEquals(0, TiffLayers.read(copy).getFirst().getOriginal());
        }
    }

    @Test
    void storesTransparentIndexedSourceWithoutFlatteningIt(@TempDir Path directory) throws Exception {
        byte[] red = {0, (byte) 255};
        byte[] green = {0, 0};
        java.awt.image.IndexColorModel palette = new java.awt.image.IndexColorModel(8, 2, red, green, green, 0);
        BufferedImage original = new BufferedImage(8, 8, BufferedImage.TYPE_BYTE_INDEXED, palette);
        original.getRaster().setSample(4, 4, 0, 1);
        Path file = directory.resolve("palette.tif");
        try (Notebook book = Notebook.blank(8, 8)) {
            book.fitImagePaper(original);
            NotebookDocuments.save(book, file, false);
        }
        try (Notebook reopened = TiffReader.open(file)) {
            BufferedImage recovered = reopened.readOriginal(0);
            assertEquals(0, recovered.getRGB(0, 0) >>> 24);
            assertEquals(Color.RED.getRGB(), recovered.getRGB(4, 4));
        }
    }

    @Test
    void movesAndFadesImageOnNewImagePage(@TempDir Path directory) throws Exception {
        Path target = directory.resolve("page.tif");
        try (Notebook book = Notebook.blank(10, 10)) {
            BufferedImage original = RasterImages.filled(15, 9, Color.BLUE);
            book.appendImage(original);
            book.adjustImage(book.readOriginal(1), new ImagePlacement(3, 1, 100, 50));
            NotebookDocuments.save(book, target, false);
        }
        try (Notebook book = TiffReader.open(target)) {
            book.select(1);
            assertEquals(new ImagePlacement(3, 1, 100, 50), book.placement(1));
            assertEquals(Color.WHITE.getRGB(), book.cachedBackground(1).getRGB(2, 1));
            Color mixed = new Color(book.cachedBackground(1).getRGB(3, 1));
            assertEquals(127, mixed.getRed(), 1);
            assertEquals(255, mixed.getBlue());
            book.adjustImage(book.readOriginal(1), ImagePlacement.FIT);
            assertEquals(Color.BLUE.getRGB(), book.cachedBackground(1).getRGB(0, 0));
        }
    }
}
