package org.dustyroom.notes.support.page;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.support.notebook.RasterChecks;

import static org.junit.jupiter.api.Assertions.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ImagePaperChecks {
    public static void assertOnlyCachedSheet(Notebook book, int active) {
        MultipageChecks.assertOnlyActiveSheetLoaded(book, active);
        assertNotNull(book.cachedBackground(active), "Visible paper " + active);
    }

    public static void assertInterruptedSelection(Notebook book, int target) throws Exception {
        try (ExecutorService worker = Executors.newSingleThreadExecutor()) {
            worker.submit(() -> {
                Thread.currentThread().interrupt();
                assertThrows(IOException.class, () -> book.select(target));
                assertTrue(Thread.currentThread().isInterrupted());
            }).get(5, TimeUnit.SECONDS);
        }
    }

    public static void assertSelectionFailsWithoutLayer(PageFixture pages, int target, String layer) throws IOException {
        Notebook book = pages.getBook();
        Path ink = book.storedPage(target).getFile();
        Path paper = book.storedBackground(target).getFile();
        assertNotEquals(paper, ink, "Only one layer should be unavailable");
        Path file = switch (layer) {
            case "ink" -> ink;
            case "paper" -> paper;
            default -> throw new IllegalArgumentException(layer);
        };

        HistoryState history = HistoryState.read(book);
        BufferedImage activeInk = book.getPage();
        BufferedImage activePaper = book.cachedBackground(book.currentIndex());
        Path held = Files.move(file, file.resolveSibling(file.getFileName() + ".held"));
        try {
            assertThrows(IOException.class, () -> book.select(target));
            assertEquals(history, HistoryState.read(book));
            assertSame(activeInk, book.getPage());
            assertSame(activePaper, book.cachedBackground(book.currentIndex()));
        } finally {
            Files.move(held, file);
        }
    }

    public static void assertVisibleLayers(PageFixture pages, int active, String sample) throws IOException {
        Notebook book = pages.getBook();
        assertOnlyCachedSheet(book, active);
        pages.assertPixel(sample);
        RasterChecks.assertPixels(book.readBackground(active), book.cachedBackground(active), "paper " + active);
    }

    public static void assertLayersMatch(PageFixture pages, String file) throws IOException {
        Notebook actual = pages.getBook();
        try (Notebook expected = TiffReader.open(pages.file(file))) {
            assertEquals(expected.pageCount(), actual.pageCount());
            for (int index = 0; index < expected.pageCount(); index++) {
                RasterChecks.assertPixels(expected.readPage(index), actual.readPage(index), "ink " + index);
                RasterChecks.assertPixels(expected.readBackground(index), actual.readBackground(index), "paper " + index);
                RasterChecks.assertPixels(expected.readOriginal(index), actual.readOriginal(index), "original " + index);
                assertEquals(expected.placement(index), actual.placement(index), "placement " + index);
            }
        }
    }

    public static void assertPlacement(PageFixture pages, String placement) {
        Notebook book = pages.getBook();
        assertEquals(pages.placement(placement), book.placement(book.currentIndex()));
    }

    public static void assertOriginal(PageFixture pages, String image) throws IOException {
        Notebook book = pages.getBook();
        pages.assertImage("adjust/" + image + ".png", book.readOriginal(book.currentIndex()));
    }

    public static int[] rendered(PageFixture pages) throws IOException {
        Notebook book = pages.getBook();
        return RasterChecks.pixels(book.readBackground(book.currentIndex()));
    }

    public static void assertRestored(PageFixture pages, int[] rendered) throws IOException {
        Notebook book = pages.getBook();
        assertEquals(1, book.currentIndex());
        assertEquals(Paper.GRID, book.getDefaultPaper());
        assertEquals(Paper.GRID, book.paper(0));
        assertEquals(Paper.IMAGE, book.paper(1));
        assertPlacement(pages, "shifted");
        pages.assertPixel("ink");
        assertArrayEquals(rendered, rendered(pages));
    }

    public static void assertComposite(PageFixture pages, String file, String sample) throws IOException {
        pages.assertJpegPixel(sample, ImageIO.read(pages.file(file).toFile()), 20);
    }

    public static void assertFadedBlue(BufferedImage image) {
        Color mixed = new Color(image.getRGB(8, 5));
        RasterChecks.assertJpegColor(new Color(127, 127, 255).getRGB(), mixed.getRGB(), 16);
    }
}
