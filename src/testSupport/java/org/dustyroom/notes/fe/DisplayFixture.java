package org.dustyroom.notes.fe;

import com.formdev.flatlaf.FlatPropertiesLaf;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import javax.imageio.ImageIO;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.FixtureFiles;
import org.dustyroom.notes.support.editor.Edt;
import org.dustyroom.notes.support.ink.InkPixels;
import org.dustyroom.notes.support.notebook.RasterChecks;

import static org.junit.jupiter.api.Assertions.*;

final class DisplayFixture implements AutoCloseable {
    private final Notebook book;
    private final PageCanvas canvas;
    private final Map<String, InkPixels> states;
    private final LookAndFeel original = UIManager.getLookAndFeel();

    DisplayFixture() throws IOException {
        states = FixtureFiles.ROOT.jsonMap("editor/paper/display.json", InkPixels.class);
        BufferedImage guide = FixtureFiles.ROOT.image("editor/images/dark-sheet-guide.png");
        book = new Notebook(FixtureFiles.ROOT.image("editor/images/dark-sheet-ink.png"));
        try {
            book.fitImagePaper(guide);
            canvas = new PageCanvas(book);
            canvas.setSize(32, 32);
        } catch (IOException | RuntimeException | Error failure) {
            book.close();
            throw failure;
        }
    }

    void theme(String name) throws Exception {
        Properties palette = new Properties();
        try (InputStream input = Appearance.class.getResourceAsStream(name + ".properties")) {
            palette.load(input);
        }
        Edt.run(() -> UIManager.setLookAndFeel(new FlatPropertiesLaf(name, palette)));
    }

    ResizeFrames resizeFrames(String theme) throws Exception {
        theme(theme);
        BufferedImage expected = FixtureFiles.ROOT.image("editor/paper/display-" + theme + ".png");
        Map<String, Dimension> sizes = FixtureFiles.ROOT.jsonMap("editor/paper/resize.json", Dimension.class);
        return Edt.call(() -> new ResizeFrames(canvas, expected, sizes));
    }

    void save(Path target) throws IOException {
        NotebookDocuments.save(book, target, true);
    }

    void assertDisplay(String state) throws Exception {
        BufferedImage image = Edt.call(() -> paint(1, new Rectangle(32, 32)));
        states.get(state).assertMatches(image, state);
        if ("dark".equals(state)) {
            Color yellow = new Color(image.getRGB(12, 12));
            assertTrue(yellow.getRed() > yellow.getBlue() + 40);
            assertTrue(yellow.getGreen() > yellow.getBlue() + 40);
        }
        assertFalse(book.isModified());
    }

    void assertClippedPaintMatchesFull() throws Exception {
        Edt.run(() -> {
            BufferedImage partial = paint(2, new Rectangle(5, 5, 12, 12));
            BufferedImage full = paint(2, new Rectangle(32, 32));
            assertArrayEquals(full.getRGB(10, 10, 24, 24, null, 0, 24),
                    partial.getRGB(10, 10, 24, 24, null, 0, 24));
        });
    }

    void assertStoredLayers(Path light, Path dark) throws IOException {
        BufferedImage expected = ImageIO.read(light.toFile());
        BufferedImage actual = ImageIO.read(dark.toFile());
        RasterChecks.assertPixels(expected, actual, "Saved TIFF across themes");
        try (Notebook reopened = TiffReader.open(dark)) {
            states.get("ink").assertMatches(reopened.getPage(), "ink");
            states.get("guide").assertMatches(reopened.cachedBackground(0), "guide");
        }
    }

    private BufferedImage paint(int scale, Rectangle clip) {
        BufferedImage image = new BufferedImage(32 * scale, 32 * scale, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.scale(scale, scale);
            graphics.clip(clip);
            canvas.paint(graphics);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    @Override
    public void close() throws Exception {
        try {
            Edt.run(() -> UIManager.setLookAndFeel(original));
        } finally {
            book.close();
        }
    }
}
