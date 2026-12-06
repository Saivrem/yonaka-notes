package org.dustyroom.notes.support.notebook;

import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.support.FixtureFiles;

import static org.junit.jupiter.api.Assertions.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RasterChecks {
    static void assertPages(FixtureFiles resources, List<String> pages, Notebook notebook) throws IOException {
        assertEquals(pages.size(), notebook.pageCount());
        for (int index = 0; index < pages.size(); index++) {
            String name = pages.get(index);
            BufferedImage expected = resources.image(name);
            BufferedImage actual = notebook.readPage(index);
            assertPixels(expected, actual, name);
        }
    }

    public static void assertPixels(BufferedImage expected, BufferedImage actual, String name) {
        assertEquals(expected.getWidth(), actual.getWidth(), name);
        assertEquals(expected.getHeight(), actual.getHeight(), name);
        assertArrayEquals(pixels(expected), pixels(actual), name);
    }

    /** Compare a lossy preview in RGB space; exact pixel contracts use assertPixels. */
    public static void assertJpegColor(int expected, int actual, int tolerance) {
        for (int shift : List.of(16, 8, 0)) {
            assertEquals((expected >>> shift) & 255, (actual >>> shift) & 255, tolerance);
        }
    }

    public static void assertJpegPaper(int[] expected, BufferedImage actual) {
        int[] colors = pixels(actual);
        assertEquals(expected.length, colors.length);
        long error = 0;
        for (int i = 0; i < colors.length; i++) {
            for (int shift : List.of(16, 8, 0)) {
                error += Math.abs(((expected[i] >>> shift) & 255) - ((colors[i] >>> shift) & 255));
            }
        }
        double average = (double) error / (3L * colors.length);
        assertTrue(average < 10, "Mean RGB error: " + average);
    }

    public static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    public static void assertSamples(FixtureFiles resources, String fixture, Path actualFile) throws IOException {
        Raster expected = resources.image(fixture).getRaster();
        Raster actual = ImageIO.read(actualFile.toFile()).getRaster();
        assertEquals(expected.getBounds(), actual.getBounds(), fixture);
        assertArrayEquals(expected.getSampleModel().getSampleSize(), actual.getSampleModel().getSampleSize(), fixture);
        assertArrayEquals(expected.getPixels(0, 0, expected.getWidth(), expected.getHeight(), (int[]) null),
                actual.getPixels(0, 0, actual.getWidth(), actual.getHeight(), (int[]) null), fixture);
    }

}
