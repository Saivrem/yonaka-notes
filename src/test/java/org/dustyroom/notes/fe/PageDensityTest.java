package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class PageDensityTest {
    @Test
    void keepsLogicalZoomAndInterpolatesTheSavedRaster(@TempDir Path directory) throws Exception {
        Path target = directory.resolve("dense.tif");
        try (Notebook notebook = Notebook.blank(50, 30)) {
            SwingUtilities.invokeAndWait(() -> {
                PageCanvas canvas = new PageCanvas(notebook);
                canvas.setSize(canvas.getPreferredSize());
                canvas.setPenWidth(2);
                Point2D point = new Point2D.Double(5.5, 7.5);
                canvas.beginStroke(point, 0);
                canvas.endStroke(point);
                assertEquals(Color.BLACK.getRGB(), canvas.page().getRGB(11, 15));
                assertEquals(0, canvas.page().getRGB(9, 15));
            });
            // A sharp edge distinguishes bilinear sampling from nearest-neighbor display.
            notebook.page().setRGB(40, 20, Color.BLACK.getRGB());
            NotebookDocuments.save(notebook, target, false);
        }
        assertEquals(100, ImageIO.read(target.toFile()).getWidth());
        try (Notebook reopened = TiffReader.open(target)) {
            SwingUtilities.invokeAndWait(() -> {
                PageCanvas canvas = new PageCanvas(reopened);
                PageWorkspace workspace = new PageWorkspace(canvas);
                workspace.setZoom(PageWorkspace.Mode.MANUAL, 400);
                workspace.setSize(300, 180);
                workspace.doLayout();
                assertEquals(new Dimension(200, 120), canvas.getSize());
                assertEquals(4.0, workspace.displayScale());
                BufferedImage display = new BufferedImage(200, 120, BufferedImage.TYPE_INT_RGB);
                Graphics2D graphics = display.createGraphics();
                try {
                    canvas.paint(graphics);
                } finally {
                    graphics.dispose();
                }
                int nearEdge = display.getRGB(80, 40) & 255;
                assertTrue(nearEdge > 0 && nearEdge < 255);
                assertEquals(Color.BLACK.getRGB(), reopened.page().getRGB(40, 20));
            });
        }
    }
}
