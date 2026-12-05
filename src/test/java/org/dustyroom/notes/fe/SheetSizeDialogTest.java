package org.dustyroom.notes.fe;

import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

class SheetSizeDialogTest {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/sheet-size/landscape.csv", numLinesToSkip = 1)
    void landscapePresetsUpdateDimensionsAndPreview(String preset, String expected) throws Exception {
        Edt.run(() -> {
            SheetForm form = new SheetForm();
            form.assertState("initial");
            form.landscapeAt("100");
            form.assertState("landscape-a4");
            form.format(preset);
            form.assertState(expected);
        });
    }

    @Test
    void customDimensionsRemainEditableUntilAPresetIsSelected() throws Exception {
        Edt.run(() -> {
            SheetForm form = new SheetForm();
            form.landscapeAt("100");
            form.format("Custom size");
            form.dimensions("50.8", "25.4");
            form.assertState("custom");
            form.format("Letter");
            form.portrait();
            form.assertState("portrait-letter");
        });
    }
}
