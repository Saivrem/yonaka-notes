package org.dustyroom.notes.fe;

import org.dustyroom.notes.be.models.ImagePlacement;
import org.dustyroom.notes.support.TestBase;
import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

class ImageAdjustmentTest extends TestBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/paper/adjustment.csv", numLinesToSkip = 1)
    void draggingPreviewUsesSheetPixelsAndKeepsInkFixed(String name, int width, int height, int fromX,
                                                         int fromY, int toX, int toY, String expected) throws Exception {
        Edt.run(() -> {
            AdjustmentFixture preview = new AdjustmentFixture();
            preview.size(width, height);
            preview.drag(fromX, fromY, toX, toY);
            assertByExpected("editor/paper/" + expected + ".json", ImagePlacement.class, preview.placement());
            preview.assertInkPreserved();
        });
    }
}
