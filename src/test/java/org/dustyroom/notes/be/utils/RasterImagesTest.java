package org.dustyroom.notes.be.utils;

import java.awt.image.BufferedImage;
import java.io.IOException;
import org.dustyroom.notes.support.notebook.RasterChecks;
import org.dustyroom.notes.support.tiff.TiffTestBase;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RasterImagesTest extends TiffTestBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/tiff/pixel-bytes.csv", numLinesToSkip = 1)
    void countsTheEntirePixelBufferForTheSaveBudget(String name, String fixture, int border, String layout, long bytes)
            throws IOException {
        BufferedImage image = displaySource(fixture, border, layout);
        assertEquals(bytes, RasterImages.pixelBytes(image));
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/tiff/display.csv", numLinesToSkip = 1)
    void displayCopyMatchesJava2D(String name, String fixture, int border, String layout) throws IOException {
        BufferedImage source = displaySource(fixture, border, layout);
        BufferedImage expected = RasterChecks.renderDisplay(source);

        BufferedImage actual = RasterImages.displayCopy(source);

        RasterChecks.assertPackedPixels(expected, actual, name);
    }
}
