package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.models.ImagePlacement;
import org.dustyroom.notes.be.utils.RasterImages;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ImageAdjustmentTest {
    @Test
    void draggingPreviewUsesSheetPixelsAndKeepsInkFixed() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            BufferedImage ink = RasterImages.blank(40, 20);
            ink.setRGB(20, 10, Color.RED.getRGB());
            ImageAdjustment adjust = new ImageAdjustment(RasterImages.filled(40, 20, Color.BLUE), ink, ImagePlacement.FIT);
            JPanel preview = (JPanel) ((BorderLayout) adjust.getLayout()).getLayoutComponent(BorderLayout.CENTER);
            preview.setSize(88, 48);
            preview.dispatchEvent(new MouseEvent(preview, MouseEvent.MOUSE_PRESSED, 0, 0, 20, 20, 1, false, MouseEvent.BUTTON1));
            preview.dispatchEvent(new MouseEvent(preview, MouseEvent.MOUSE_DRAGGED, 0, MouseEvent.BUTTON1_DOWN_MASK,
                    36, 28, 0, false, MouseEvent.NOBUTTON));
            assertEquals(new ImagePlacement(8, 4, 100, 100), adjust.getPlacement());
            assertEquals(Color.RED.getRGB(), ink.getRGB(20, 10));
        });
    }
}
