package org.dustyroom.notes.fe;

import java.awt.Color;
import javax.swing.JButton;
import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.*;

@Isolated("Changes the application language while checking editor controls")
class InkColorPanelTest extends CanvasTestBase {
    @Test
    void synchronizesWheelBrightnessChannelsAndHexWithoutApplyingPartialInput() throws Exception {
        Edt.run(() -> {
            ColorPanelFixture panel = new ColorPanelFixture();
            panel.assertState("initial");
            panel.editHex("green");
            panel.assertState("green");
            panel.editRed("outOfRange");
            panel.assertState("invalidRed");
            panel.editRed("maximum");
            panel.assertState("red");
            panel.editHex("partial");
            panel.assertState("partialHex");

            panel.editHex("black");
            panel.pickRedOnWheel();
            panel.assertState("wheel");
            panel.setBrightness(128);
            panel.assertState("dim");
            panel.setBrightness(0);
            panel.setBrightness(255);
            panel.assertState("wheel");
        });
    }

    @ParameterizedTest(name = "Swatch in {0}")
    @CsvFileSource(resources = "/editor/color/labels.csv", numLinesToSkip = 1)
    void swatchBetweenWidthAndClearTracksTheToolMenuAndLanguage(String language, String label) throws Exception {
        onCanvas("color-controls", canvas -> {
            JButton swatch = ColorPanelFixture.assertSwatchPlacement(canvas);
            canvas.click("Red");
            assertEquals(new InkSwatch(new Color(0x9f423a)), swatch.getIcon());
            canvas.click("Eraser");
            assertFalse(swatch.isEnabled());
            canvas.click("Selection");
            assertFalse(swatch.isEnabled());
            canvas.click("Pen");
            assertTrue(swatch.isEnabled());
            ColorPanelFixture.assertLocalizedSwatch(swatch, language, label);
        });
    }
}
