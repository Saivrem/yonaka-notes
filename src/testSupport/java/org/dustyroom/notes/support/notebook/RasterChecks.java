package org.dustyroom.notes.support.notebook;

import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.io.IOException;
import java.io.InputStream;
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
            BufferedImage expected = image(resources, name);
            BufferedImage actual = notebook.readPage(index);
            assertEquals(expected.getWidth(), actual.getWidth(), name);
            assertEquals(expected.getHeight(), actual.getHeight(), name);
            assertArrayEquals(pixels(expected), pixels(actual), name);
        }
    }

    private static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    public static void assertSamples(FixtureFiles resources, String fixture, Path actualFile) throws IOException {
        Raster expected = image(resources, fixture).getRaster();
        Raster actual = ImageIO.read(actualFile.toFile()).getRaster();
        assertEquals(expected.getBounds(), actual.getBounds(), fixture);
        assertArrayEquals(expected.getSampleModel().getSampleSize(), actual.getSampleModel().getSampleSize(), fixture);
        assertArrayEquals(expected.getPixels(0, 0, expected.getWidth(), expected.getHeight(), (int[]) null),
                actual.getPixels(0, 0, actual.getWidth(), actual.getHeight(), (int[]) null), fixture);
    }

    private static BufferedImage image(FixtureFiles resources, String fixture) throws IOException {
        try (InputStream input = resources.open(fixture)) {
            BufferedImage image = ImageIO.read(input);
            assertNotNull(image, fixture);
            return image;
        }
    }
}
