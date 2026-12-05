package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.editor.Edt;

import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
final class DensityFixture {
    private final CanvasFixture canvas;

    void fractionalTap(double x, double y) {
        PageCanvas page = canvas.getPage();
        page.setPenWidth(2);
        Point2D point = new Point2D.Double(x, y);
        page.beginStroke(point, 0);
        page.endStroke(point);
    }

    void saveSharpEdge(Path target) throws IOException {
        Notebook book = canvas.getPage().getNotebook();
        book.getPage().setRGB(40, 20, Color.BLACK.getRGB());
        NotebookDocuments.save(book, target, false);
        assertEquals(100, ImageIO.read(target.toFile()).getWidth());
    }

    void assertReopenedAtFourTimesZoom(Path target) throws Exception {
        try (Notebook reopened = TiffReader.open(target)) {
            Edt.run(() -> {
                PageCanvas display = new PageCanvas(reopened);
                PageWorkspace workspace = new PageWorkspace(display);
                workspace.setZoom(ZoomMode.MANUAL, 400);
                workspace.setSize(300, 180);
                workspace.doLayout();
                assertEquals(new Dimension(200, 120), display.getSize());
                assertEquals(4.0, workspace.displayScale());
                BufferedImage raster = CanvasFixture.painted(display);
                int nearEdge = raster.getRGB(80, 40) & 255;
                assertTrue(nearEdge > 0 && nearEdge < 255, "Bilinear sample at the edge");
                canvas.assertPixels("edge", reopened.getPage());
            });
        }
    }
}
