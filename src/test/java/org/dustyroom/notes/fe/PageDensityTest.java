package org.dustyroom.notes.fe;

import java.nio.file.Path;
import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.Test;

class PageDensityTest extends CanvasTestBase {
    @Test
    void keepsLogicalZoomAndInterpolatesTheSavedRaster() throws Exception {
        CanvasFixture canvas = canvas("density");
        DensityFixture sheet = new DensityFixture(canvas);
        Edt.run(() -> {
            canvas.open();
            sheet.fractionalTap(5.5, 7.5);
            canvas.assertInk("fractional");
        });
        Path file = workspace.resolve("dense.tif");
        sheet.saveSharpEdge(file);
        sheet.assertReopenedAtFourTimesZoom(file);
    }
}
