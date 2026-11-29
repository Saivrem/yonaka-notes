package org.dustyroom.notes.be.models;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.dustyroom.notes.be.services.NotebookDocuments;

import static org.junit.jupiter.api.Assertions.*;

class InkArchiveTest {
    @Test
    void nativeSamplesRoundTripInBothDirections() throws Exception {
        for (int type : List.of(BufferedImage.TYPE_USHORT_GRAY, BufferedImage.TYPE_INT_ARGB,
                BufferedImage.TYPE_3BYTE_BGR, BufferedImage.TYPE_BYTE_INDEXED)) {
            BufferedImage page = new BufferedImage(39, 35, type);
            InkEdit edit = new InkEdit(0, 1);
            for (Point point : List.of(new Point(3, 4), new Point(38, 34))) {
                edit.capture(page, point.x, point.y);
                page.getRaster().setSample(point.x, point.y, 0, 123);
            }
            assertTrue(edit.finish(page));
            edit.spill(Runnable::run);
            try {
                assertFalse(edit.applyResident(page, false));
                edit.prepareReplay(page, false).accept(page);
                assertEquals(0, page.getRaster().getSample(38, 34, 0));
                edit.prepareReplay(page, true).accept(page);
                assertEquals(123, page.getRaster().getSample(3, 4, 0));
                assertEquals(123, page.getRaster().getSample(38, 34, 0));
                assertFalse(edit.applyResident(page, true));
            } finally {
                edit.discard(Runnable::run);
            }
        }
    }

    @Test
    void damagedArchiveDoesNotPartiallyReplay() throws Exception {
        BufferedImage page = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        InkEdit edit = new InkEdit(0, 1);
        edit.capture(page, 1, 1);
        edit.capture(page, 40, 40);
        page.setRGB(1, 1, -1);
        page.setRGB(40, 40, -1);
        assertTrue(edit.finish(page));
        InkArchive archive = InkArchive.write(edit.tiles.values());
        Path file = archive.file;
        try {
            byte[] contents = Files.readAllBytes(file);
            contents[30] ^= 1;
            Files.write(file, contents);
            assertThrows(IOException.class, () -> archive.read(page, false).accept(page));
            assertEquals(-1, page.getRGB(1, 1));
            assertEquals(-1, page.getRGB(40, 40));
        } finally {
            archive.close();
        }
        assertFalse(Files.exists(file));
    }

    @Test
    void sharedBudgetSpillsOldestAndKeepsFiveAcrossSaveAndRedo(@TempDir Path folder) throws Exception {
        int size = 1280;
        BufferedImage page = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < size; x++) {
            int[] column = new int[size];
            Arrays.fill(column, 0xff000000 | x);
            page.setRGB(x, 0, 1, size, column, 0, 1);
        }
        try (Notebook book = new Notebook(page)) {
            for (int i = 0; i < 5; i++) {
                book.moveInk(new Rectangle(0, 0, size - 1, size), 1, 0);
            }
            NotebookDocuments.save(book, folder.resolve("five.tif"), false);
            for (int i = 0; i < 4; i++) {
                assertTrue(book.replayActiveInk(false));
            }
            // If the writer is still busy, return the first step to Undo and retry.
            assertTimeoutPreemptively(Duration.ofSeconds(10), () -> {
                while (book.replayActiveInk(false)) {
                    book.redo();
                    Thread.sleep(10);
                }
            });
            book.undo();
            assertFalse(book.canUndo());
            assertEquals(0xff000064, page.getRGB(100, 100));
            assertFalse(book.replayActiveInk(true));
            for (int i = 0; i < 5; i++) {
                book.redo();
            }
            assertEquals(0xff00005f, page.getRGB(100, 100));
            assertFalse(book.isModified());
        }
    }
}
