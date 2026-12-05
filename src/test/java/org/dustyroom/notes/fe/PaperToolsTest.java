package org.dustyroom.notes.fe;

import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

class PaperToolsTest extends CanvasTestBase {
    @ParameterizedTest(name = "Erase over {1} paper after {0}")
    @CsvFileSource(resources = "/editor/paper/patterns.csv", numLinesToSkip = 1)
    void toolbarPersistsPaperAndEraserRevealsTheUnchangedPattern(Paper previous, Paper preset, boolean center,
                                                                 boolean vertical, boolean horizontal) throws Exception {
        CanvasFixture canvas = canvas("paper-tools");
        Edt.run(canvas::open);
        PaperToolbarFixture paper = new PaperToolbarFixture(canvas);
        paper.change(previous, preset);
        Edt.run(() -> {
            int originalPaper = paper.assertPattern(center, vertical, horizontal);
            canvas.click("Pen");
            canvas.getPage().setPenWidth(9);
            canvas.gesture("tap");
            paper.assertDrawn();
            canvas.click("Eraser");
            canvas.gesture("tap");
            paper.assertErased(originalPaper);
        });
    }

    @ParameterizedTest(name = "{0} at width {1}")
    @CsvFileSource(resources = "/editor/paper/taper.csv", numLinesToSkip = 1)
    void allSizesTaperPenAndEraserAcrossOneGesture(String tool, int width, double tip, double middle,
                                                    double full, double tolerance) throws Exception {
        onCanvas("paper-tools", canvas -> {
            PaperToolbarFixture paper = new PaperToolbarFixture(canvas);
            paper.prepareStrip(tool, width);
            canvas.gesture("pressure");
            paper.assertTaper(tool, tip, middle, full, tolerance);
        });
    }
}
