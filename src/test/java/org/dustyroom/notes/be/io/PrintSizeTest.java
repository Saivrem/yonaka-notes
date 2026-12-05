package org.dustyroom.notes.be.io;

import java.util.List;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.SheetSize;
import org.dustyroom.notes.support.tiff.PrintedPage;
import org.dustyroom.notes.support.tiff.TiffTestBase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.*;

class PrintSizeTest extends TiffTestBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/print/valid.csv", numLinesToSkip = 1)
    void roundsPhysicalDimensionsToPixels(String format, double mmWidth, double mmHeight, int dpi, int width, int height) {
        assertEquals(new SheetSize(width, height, dpi), SheetSize.millimetres(mmWidth, mmHeight, dpi));
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/print/invalid.csv", numLinesToSkip = 1)
    void rejectsInvalidDimensionsBeforeAllocation(String reason, double width, double height, int dpi) {
        assertThrows(IllegalArgumentException.class, () -> SheetSize.millimetres(width, height, dpi));
    }

    @Test
    void preservesImportedCentimetresAndIndependentPageResolutions() throws Exception {
        List<PrintedPage> expected = resources.jsonList("print/pages.json", PrintedPage.class);
        Notebook book = openNotebook(install("print/centimetres.tif"));
        assertEquals(expected.getFirst(), PrintedPage.read(book, 0));
        book.appendWithSamePaper();
        assertEquals(expected.get(1), PrintedPage.read(book, 1));
        book.append(SheetSize.millimetres(25.4, 50.8, 150));

        Notebook reopened = saveAndReopen(book, workspace.resolve("notebook.tif"), true);
        assertEquals(expected, PrintedPage.readAll(reopened));
    }
}
