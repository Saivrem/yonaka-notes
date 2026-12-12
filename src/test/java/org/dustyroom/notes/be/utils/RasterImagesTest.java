package org.dustyroom.notes.be.utils;

import java.awt.image.BufferedImage;
import java.io.IOException;
import org.dustyroom.notes.support.notebook.RasterChecks;
import org.dustyroom.notes.support.tiff.TiffTestBase;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

class RasterImagesTest extends TiffTestBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/tiff/display.csv", numLinesToSkip = 1)
    void displayCopyMatchesJava2D(String name, String fixture, int border, boolean premultiply) throws IOException {
        BufferedImage source = displaySource(fixture, border, premultiply);
        BufferedImage expected = RasterChecks.renderDisplay(source);

        BufferedImage actual = RasterImages.displayCopy(source);

        RasterChecks.assertPackedPixels(expected, actual, name);
    }
}
