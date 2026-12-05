package org.dustyroom.notes.be.models;

import java.awt.Color;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class DeletePageTest {
    @Test
    void restoresFirstMiddleAndLastWithTheirNeighbors(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("sheets.tif");
        try (Notebook book = Notebook.blank(8, 8)) {
            book.append();
            book.append();
            for (int index = 0; index < 3; index++) {
                book.select(index);
                Point dot = new Point(3 + index * 4, 4);
                book.draw(dot, dot, 2);
            }
            NotebookDocuments.save(book, file, false);
        }
        for (int removed = 0; removed < 3; removed++) {
            try (Notebook book = TiffReader.open(file)) {
                book.deletePage(removed);
                assertEquals(2, book.pageCount());
                assertEquals(Math.min(removed, 1), book.currentIndex());
                assertTrue(book.isModified());
                Path copy = directory.resolve("without-" + removed + ".tif");
                NotebookDocuments.save(book, copy, true);
                try (Notebook saved = TiffReader.open(copy)) {
                    assertEquals(2, saved.pageCount());
                    for (int index = 0; index < 2; index++) {
                        int original = index >= removed ? index + 1 : index;
                        assertEquals(Color.BLACK.getRGB(), saved.readPage(index).getRGB(3 + original * 4, 4));
                    }
                }
                book.undo();
                assertEquals(removed, book.currentIndex());
                assertEquals(3, book.pageCount());
                assertEquals(Color.BLACK.getRGB(), book.getPage().getRGB(3 + removed * 4, 4));
                assertTrue(book.isModified());
                book.redo();
                assertFalse(book.isModified());
            }
        }
    }

    @Test
    void restoresUnsavedInkAndEditableImageAfterReplacingSource(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("replace.tif");
        Point dot = new Point(10, 10);
        ImagePlacement placement = new ImagePlacement(2, 3, 80, 65);
        try (Notebook book = Notebook.blank(12, 12)) {
            book.append(SheetSize.millimetres(25.4, 50.8, 72));
            BufferedImage original = new BufferedImage(10, 7, BufferedImage.TYPE_INT_ARGB);
            original.setRGB(5, 3, Color.MAGENTA.getRGB());
            book.fitImagePaper(original);
            book.append();
            NotebookDocuments.save(book, file, true);
            book.select(1);
            book.adjustImage(original, placement);
            book.draw(dot, dot, 3);
            int[] paper = book.readBackground(1).getRGB(0, 0, 72, 144, null, 0, 72);
            book.deletePage(1);
            NotebookDocuments.save(book, file, false);
            book.draw(dot, dot, 3);
            book.undo();
            assertEquals(2, book.pageCount());
            assertEquals(0, book.getPage().getRGB(10, 10));
            book.undo();
            assertEquals(1, book.currentIndex());
            assertEquals(3, book.pageCount());
            assertEquals(Color.BLACK.getRGB(), book.getPage().getRGB(10, 10));
            assertEquals(PrintResolution.dpi(72), book.resolution(1));
            assertEquals(Paper.IMAGE, book.paper(1));
            assertEquals(placement, book.placement(1));
            assertEquals(Color.MAGENTA.getRGB(), book.readOriginal(1).getRGB(5, 3));
            assertArrayEquals(paper, book.readBackground(1).getRGB(0, 0, 72, 144, null, 0, 72));
            book.redo();
            book.redo();
            assertEquals(2, book.pageCount());
            assertEquals(Color.BLACK.getRGB(), book.getPage().getRGB(10, 10));
        }
    }

    @Test
    void releasesStagedInkWhenDeletionExpires() throws Exception {
        try (Notebook book = Notebook.blank(16, 16)) {
            book.append();
            book.deletePage(0);
            book.undo();
            Path staged = book.storedPage(0).getFile();
            book.redo();
            for (int step = 0; step < 4; step++) {
                Point dot = new Point(2 + step * 5, 8);
                book.draw(dot, dot, 2);
            }
            assertTrue(Files.exists(staged));
            book.clearInk();
            assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
                while (Files.exists(staged)) {
                    Thread.sleep(10);
                }
            });
        }
    }

    @Test
    void keepsPageAndHistoryWhenSnapshotFails(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("unavailable.tif");
        try (Notebook book = Notebook.blank(8, 8)) {
            book.append();
            book.append();
            NotebookDocuments.save(book, file, false);
        }
        try (Notebook book = TiffReader.open(file)) {
            assertNull(book.cachedPage(2));
            Files.move(file, directory.resolve("moved.tif"));
            assertThrows(IOException.class, () -> book.deletePage(2));
            assertEquals(3, book.pageCount());
            assertEquals(0, book.currentIndex());
            assertFalse(book.canUndo());
            assertFalse(book.isModified());
        }
    }

    @Test
    void retainsFiveMixedStepsAndRejectsDeletingOnlySheet() throws Exception {
        try (Notebook book = Notebook.blank(16, 16)) {
            assertThrows(IllegalStateException.class, () -> book.deletePage(0));
            assertFalse(book.canUndo());
            for (int i = 0; i < 3; i++) {
                book.append();
            }
            book.deletePage(0);
            book.deletePage(1);
            book.deletePage(0);
            for (int i = 0; i < 3; i++) {
                Point dot = new Point(3 + i * 6, 8);
                book.draw(dot, dot, 2);
            }
            for (int i = 0; i < 5; i++) {
                assertTrue(book.canUndo());
                book.undo();
            }
            assertFalse(book.canUndo());
            assertEquals(3, book.pageCount());
            assertEquals(1, book.currentIndex());
        }
    }
}
