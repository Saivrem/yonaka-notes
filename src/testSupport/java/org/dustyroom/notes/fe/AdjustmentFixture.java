package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.swing.JPanel;
import org.dustyroom.notes.be.models.ImagePlacement;
import org.dustyroom.notes.support.FixtureFiles;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

final class AdjustmentFixture {
    private final BufferedImage ink;
    private final int[] originalInk;
    private final ImageAdjustment editor;
    private final JPanel preview;

    AdjustmentFixture() throws IOException {
        ink = FixtureFiles.ROOT.image("editor/images/adjustment-ink.png");
        originalInk = CanvasFiles.region(ink, ink.getWidth(), ink.getHeight());
        editor = new ImageAdjustment(FixtureFiles.ROOT.image("editor/images/adjustment-guide.png"), ink, ImagePlacement.FIT);
        preview = (JPanel) ((BorderLayout) editor.getLayout()).getLayoutComponent(BorderLayout.CENTER);
    }

    void size(int width, int height) {
        preview.setSize(width, height);
    }

    void drag(int fromX, int fromY, int toX, int toY) {
        preview.dispatchEvent(new MouseEvent(preview, MouseEvent.MOUSE_PRESSED, 0, 0,
                fromX, fromY, 1, false, MouseEvent.BUTTON1));
        preview.dispatchEvent(new MouseEvent(preview, MouseEvent.MOUSE_DRAGGED, 0, MouseEvent.BUTTON1_DOWN_MASK,
                toX, toY, 0, false, MouseEvent.NOBUTTON));
    }

    ImagePlacement placement() {
        return editor.getPlacement();
    }

    void assertInkPreserved() {
        assertArrayEquals(originalInk, CanvasFiles.region(ink, ink.getWidth(), ink.getHeight()));
    }
}
