package org.dustyroom.notes.fe;

import java.nio.file.Path;
import org.dustyroom.notes.support.ProfileTestBase;
import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

@Isolated("Changes the Swing look and feel")
class SheetDisplayTest extends ProfileTestBase {
    @Test
    void switchesLiveAndSavesIdenticalColorLayers() throws Exception {
        Path light = workspace.resolve("light.tif");
        Path dark = workspace.resolve("dark.tif");
        try (DisplayFixture sheet = Edt.call(DisplayFixture::new)) {
            sheet.save(light);
            sheet.theme("ayu-dark");
            sheet.assertDisplay("dark");
            sheet.save(dark);
            sheet.assertClippedPaintMatchesFull();
            sheet.theme("ayu-light");
            sheet.assertDisplay("light");
            sheet.assertStoredLayers(light, dark);
        }
    }
}
