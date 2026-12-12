package org.dustyroom.notes.support.page;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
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
    public static void assertOnlyCachedPaper(Notebook book, int active) {
        assertEquals(active, book.currentIndex());
        for (int index = 0; index < book.pageCount(); index++) {
            if (index == active) {
                assertNotNull(book.cachedBackground(index), "Visible paper " + index);
            } else {
                assertNull(book.cachedBackground(index), "Inactive paper " + index);
            }
        }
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
