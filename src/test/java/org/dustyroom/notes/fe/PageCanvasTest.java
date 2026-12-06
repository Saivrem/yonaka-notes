package org.dustyroom.notes.fe;

import org.dustyroom.notes.be.models.DrawingTool;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.*;

class PageCanvasTest extends CanvasTestBase {
    @Test
    void mapsDoubleWidthPaperAndConnectsSparseEventsThroughRelease() throws Exception {
        onCanvas("sparse-mouse", canvas -> {
            canvas.getPage().setPenWidth(1);
            canvas.gesture("line");
            canvas.assertInk("line");
            StrokeChecks.assertSymmetricCaps(canvas.getPage().page());
            canvas.gesture("tap");
            canvas.assertInk("tap");
            StrokeChecks.assertRoundTap(canvas.getPage().page());
        });
    }

    @Test
    void ignoresMarginAndSecondaryPressesAndResetsOnPageChange() throws Exception {
        onCanvas("margin", canvas -> {
            canvas.getPage().setPenWidth(1);
            canvas.gesture("outside");
            canvas.assertInk("ignored");
            canvas.gesture("crossEdge");
            canvas.assertInk("edge");
            canvas.showFreshSheet();
            canvas.gesture("release");
            canvas.assertInk("newPage");
        });
    }

    @Test
    void widthControlAffectsSubsequentStrokesOnly() throws Exception {
        onCanvas("width-control", canvas -> {
            assertEquals(2, canvas.width().getValue());
            canvas.gesture("press");
            canvas.width().setValue(5);
            canvas.gesture("release");
            canvas.gesture("nextStroke");
            canvas.width().setValue(2);
            canvas.assertInk("widths");
            StrokeChecks.assertHalfCoveredEdges(canvas.getPage().page());
        });
    }

    @Test
    void tabletGestureUsesPressureAndIgnoresDuplicateMouseEvents() throws Exception {
        onCanvas("tablet", canvas -> {
            canvas.getPage().setNativeInput(true);
            canvas.getPage().setPenWidth(9);
            canvas.gesture("mouse");
            canvas.gesture("penDown");
            canvas.getPage().setPenWidth(1);
            canvas.gesture("penStroke");
            canvas.assertInk("gesture");
        });
    }

    @Test
    void jpenPressureDrawsOneTaperedStrokeAndLiftingStopsTheStroke() throws Exception {
        onCanvas("jpen-pressure", canvas -> {
            canvas.useJPen(9);
            canvas.gesture("pen");
            canvas.assertInk("pressureStroke");
            canvas.undo();
            canvas.assertInk("blank");
        });
    }

    @Test
    void jpenMouseUsesThePresetWidthForThePrimaryButton() throws Exception {
        onCanvas("jpen-pressure", canvas -> {
            canvas.useJPen(9);
            canvas.gesture("cursor");
            canvas.assertInk("mouseStroke");
        });
    }

    @Test
    void jpenKeepsPenAndMouseStrokesSeparateWhenTheirPacketsInterleave() throws Exception {
        onCanvas("jpen-pressure", canvas -> {
            canvas.useJPen(9);
            canvas.gesture("penWithMouseHover");
            canvas.assertInk("penLine");
            canvas.gesture("mouseTakesContact");
            canvas.assertInk("separateLines");
            canvas.undo();
            canvas.assertInk("penLine");
            canvas.undo();
            canvas.assertInk("bothLinesCleared");
        });
    }

    @Test
    void paintsCurrentInkDuringDrawingAndAfterEraseUndoAndRedo() throws Exception {
        onCanvas("repaint", canvas -> {
            canvas.assertRenderedPage();
            canvas.getPage().selectTool(DrawingTool.HIGHLIGHTER);
            canvas.gesture("highlight");
            canvas.assertRenderedPage();
            canvas.gesture("finish");
            canvas.assertRenderedPage();
            canvas.getPage().selectTool(DrawingTool.ERASER);
            canvas.gesture("erase");
            canvas.assertRenderedPage();
            canvas.undo();
            canvas.assertRenderedPage();
            canvas.redo();
            canvas.assertRenderedPage();
        });
    }

    @Test
    void mouseEraserMatchesPreviewAndPreservesPenSize() throws Exception {
        onCanvas("eraser", canvas -> {
            canvas.getPage().selectTool(DrawingTool.ERASER);
            assertEquals(2.4, canvas.getPage().previewWidth(), 1e-9);
            canvas.gesture("line");
            assertEquals(2.4, StrokeChecks.erasedWidth(canvas.getPage().page(), 24), 0.13);
            canvas.getPage().selectTool(DrawingTool.PEN);
            assertEquals(2, canvas.getPage().previewWidth());
        });
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/canvas/preset-menus.csv", numLinesToSkip = 1)
    void nativeInputResumesOnCanvasAfterMenuDismissal(String name, boolean submenu) throws Exception {
        onCanvas("hover", canvas -> {
            canvas.attachCanvasToRoot();
            canvas.gesture("nativeHover");
            canvas.assertPreview("cursor");
            canvas.usePresetMenu(submenu);
            canvas.gesture("nativeHover");
            canvas.assertPreview("cursor");
        });
    }

    @Test
    void hoveringPreviewsTheZoomedDiameterWithoutEditingInk() throws Exception {
        onCanvas("hover", canvas -> {
            canvas.getPage().setPenWidth(4);
            canvas.gesture("hover");
            canvas.assertPreview("cursor");
            canvas.assertInk("unmarked");
            assertFalse(canvas.getPage().getNotebook().isModified());
            canvas.assertRenderedPage();
        });
    }
}
