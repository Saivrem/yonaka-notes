package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.utils.RasterImages;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class NotebookWindowTest {
    @Test
    void newNotebookMenuReplacesTheDisplayedPage() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            NotebookWindow.installEditor(root);
            JScrollPane scroll = (JScrollPane) root.getContentPane().getComponent(0);
            JLabel page = (JLabel) scroll.getViewport().getView();
            BufferedImage first = displayedImage(page);
            first.setRGB(0, 0, Color.BLACK.getRGB());

            JMenu file = root.getJMenuBar().getMenu(0);
            JMenuItem newNotebook = file.getItem(0);
            assertEquals("File", file.getText());
            assertEquals("New Notebook", newNotebook.getText());
            newNotebook.doClick();

            BufferedImage second = displayedImage(page);
            assertNotSame(first, second);
            assertEquals(Color.WHITE.getRGB(), second.getRGB(0, 0));
            assertEquals(Color.BLACK.getRGB(), first.getRGB(0, 0));
        });
    }

    @Test
    void openMenuLoadsAPageAndKeepsItAfterFailureOrCancellation(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("selected.TIF");
        ImageIO.write(RasterImages.filled(7, 3, Color.GREEN), "TIFF", file.toFile());
        AtomicReference<Path> selection = new AtomicReference<>(file);
        AtomicReference<String> error = new AtomicReference<>();
        JRootPane root = new JRootPane();
        SwingUtilities.invokeAndWait(() -> NotebookWindow.installEditor(root, selection::get, error::set));

        openAndWait(root);
        AtomicReference<BufferedImage> loaded = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            loaded.set(currentPage(root));
            assertEquals(7, loaded.get().getWidth());
            assertEquals(3, loaded.get().getHeight());
            assertEquals(Color.GREEN.getRGB(), loaded.get().getRGB(6, 2));
            assertNull(error.get());
        });

        selection.set(directory.resolve("missing.tif"));
        openAndWait(root);
        SwingUtilities.invokeAndWait(() -> {
            assertSame(loaded.get(), currentPage(root));
            assertTrue(error.get().contains("missing.tif"));

            selection.set(null);
            error.set(null);
            root.getJMenuBar().getMenu(0).getItem(1).doClick();
            assertSame(loaded.get(), currentPage(root));
            assertNull(error.get());
        });
    }

    private static void openAndWait(JRootPane root) throws Exception {
        CountDownLatch finished = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            JMenu file = root.getJMenuBar().getMenu(0);
            file.addPropertyChangeListener("enabled", event -> {
                if (file.isEnabled()) {
                    finished.countDown();
                }
            });
            JMenuItem open = file.getItem(1);
            assertEquals("Open…", open.getText());
            open.doClick();
            assertFalse(file.isEnabled());
        });
        assertTrue(finished.await(5, TimeUnit.SECONDS));
    }

    private static BufferedImage currentPage(JRootPane root) {
        JScrollPane scroll = (JScrollPane) root.getContentPane().getComponent(0);
        return displayedImage((JLabel) scroll.getViewport().getView());
    }

    private static BufferedImage displayedImage(JLabel page) {
        ImageIcon icon = (ImageIcon) page.getIcon();
        return (BufferedImage) icon.getImage();
    }
}
