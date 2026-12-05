package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.FixtureFiles;

import static org.junit.jupiter.api.Assertions.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class CanvasFiles {
    static void placeInk(CanvasFixture canvas, String fixture, int x, int y) throws IOException {
        BufferedImage ink = FixtureFiles.ROOT.image(fixture);
        Graphics2D graphics = canvas.getPage().page().createGraphics();
        try {
            graphics.drawImage(ink, x, y, null);
        } finally {
            graphics.dispose();
        }
    }

    static void prepareMarkedGridPage(CanvasFixture canvas) throws IOException {
        Notebook book = canvas.getPage().getNotebook();
        book.getPage().setRGB(30, 30, Color.RED.getRGB());
        book.append();
        book.setPaper(1, Paper.GRID);
        book.getPage().setRGB(500, 800, Color.BLUE.getRGB());
    }

    static void assertClearedGridRoundTrip(CanvasFixture canvas, Path file) throws IOException {
        NotebookDocuments.save(canvas.getPage().getNotebook(), file, true);
        try (Notebook reopened = TiffReader.open(file)) {
            canvas.assertPixels("first", reopened.getPage());
            assertEquals(Paper.GRID, reopened.paper(1));
            reopened.select(1);
            canvas.assertPixels("cleared", reopened.getPage());
        }
    }

    static int[] region(BufferedImage page, int width, int height) {
        return page.getRGB(0, 0, width, height, null, 0, width);
    }

    static void assertRegionRoundTrip(CanvasFixture canvas, Path file, int width, int height) throws IOException {
        Notebook notebook = canvas.getPage().getNotebook();
        int[] expected = region(notebook.getPage(), width, height);
        NotebookDocuments.save(notebook, file, true);
        try (Notebook reopened = TiffReader.open(file)) {
            assertArrayEquals(expected, region(reopened.getPage(), width, height));
        }
    }

    static void assertToolLayers(CanvasFixture canvas, Path file) throws IOException {
        Notebook notebook = canvas.getPage().getNotebook();
        int pencil = notebook.getPage().getRGB(40, 40);
        assertNotEquals(0, pencil);
        NotebookDocuments.save(notebook, file, true);
        canvas.assertPixels("composite", ImageIO.read(file.toFile()));
        try (Notebook reopened = TiffReader.open(file)) {
            assertEquals(pencil, reopened.getPage().getRGB(40, 40));
            canvas.assertPixels("reopened", reopened.getPage());
        }
    }
}
