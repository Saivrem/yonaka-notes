package org.dustyroom.notes.fe;

import com.formdev.flatlaf.FlatPropertiesLaf;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Properties;
import javax.imageio.ImageIO;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SheetDisplayTest {
    private static final Color PAPER = new Color(0x0d1017);

    @Test
    void switchesLiveAndSavesIdenticalColorLayers(@TempDir Path directory) throws Exception {
        BufferedImage guide = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        guide.setRGB(4, 4, Color.CYAN.getRGB());
        Path light = directory.resolve("light.tif");
        Path dark = directory.resolve("dark.tif");
        try (Notebook book = new Notebook(new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB))) {
            book.fitImagePaper(guide);
            book.getPage().setRGB(8, 8, Color.BLACK.getRGB());
            book.getPage().setRGB(12, 12, 0x40ffff00);
            PageCanvas canvas = new PageCanvas(book);
            canvas.setSize(32, 32);
            NotebookDocuments.save(book, light, true);
            SwingUtilities.invokeAndWait(() -> {
                LookAndFeel original = UIManager.getLookAndFeel();
                try {
                    setTheme("ayu-dark");
                    BufferedImage display = paint(canvas, 1, new Rectangle(32, 32));
                    assertEquals(PAPER.getRGB(), display.getRGB(0, 0));
                    assertEquals(Color.WHITE.getRGB(), display.getRGB(8, 8));
                    assertEquals(Color.CYAN.getRGB(), display.getRGB(4, 4));
                    Color yellow = new Color(display.getRGB(12, 12));
                    assertTrue(yellow.getRed() > yellow.getBlue() + 40);
                    assertTrue(yellow.getGreen() > yellow.getBlue() + 40);
                    assertFalse(book.isModified());
                    assertDoesNotThrow(() -> NotebookDocuments.save(book, dark, true));
                    BufferedImage partial = paint(canvas, 2, new Rectangle(5, 5, 12, 12));
                    BufferedImage full = paint(canvas, 2, new Rectangle(32, 32));
                    assertArrayEquals(full.getRGB(10, 10, 24, 24, null, 0, 24),
                            partial.getRGB(10, 10, 24, 24, null, 0, 24));
                    setTheme("ayu-light");
                    assertEquals(Color.BLACK.getRGB(), paint(canvas, 1, new Rectangle(32, 32)).getRGB(8, 8));
                } finally {
                    assertDoesNotThrow(() -> UIManager.setLookAndFeel(original));
                }
            });
        }
        BufferedImage original = ImageIO.read(light.toFile());
        BufferedImage saved = ImageIO.read(dark.toFile());
        assertArrayEquals(original.getRGB(0, 0, 32, 32, null, 0, 32), saved.getRGB(0, 0, 32, 32, null, 0, 32));
        try (Notebook reopened = TiffReader.open(dark)) {
            assertEquals(0x40ffff00, reopened.getPage().getRGB(12, 12));
            assertEquals(Color.BLACK.getRGB(), reopened.getPage().getRGB(8, 8));
            assertEquals(Color.CYAN.getRGB(), reopened.cachedBackground(0).getRGB(4, 4));
        }
    }

    private static void setTheme(String name) {
        assertDoesNotThrow(() -> {
            Properties palette = new Properties();
            try (InputStream input = Appearance.class.getResourceAsStream(name + ".properties")) {
                palette.load(input);
            }
            UIManager.setLookAndFeel(new FlatPropertiesLaf(name, palette));
        });
    }

    private static BufferedImage paint(PageCanvas canvas, int scale, Rectangle clip) {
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
}
