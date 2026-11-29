package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.utils.RasterImages;
import org.junit.jupiter.api.Test;
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.models.NotebookCover;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class NotebookWindowTest {
    @Test
    void newNotebookMenuReplacesTheDisplayedPage(@TempDir Path directory) throws Exception {
        JRootPane root = new JRootPane();
        AtomicReference<BufferedImage> initial = new AtomicReference<>();
        Path target = directory.resolve("new.tif");
        CountDownLatch created = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            NotebookFiles files = NotebookWindow.installEditor(root, new Appearance(),
                    () -> new NotebookInfo(null, "Sketches", "Travel", NotebookCover.CLAY),
                    () -> null, () -> target, message -> fail(message), () -> NotebookFiles.Decision.CANCEL, () -> {});
            files.addPropertyChangeListener("documentOpened", event -> created.countDown());
            BufferedImage first = currentPage(root);
            initial.set(first);
            first.setRGB(0, 0, Color.BLACK.getRGB());

            JMenu file = root.getJMenuBar().getMenu(0);
            JMenuItem newNotebook = file.getItem(0);
            String[] menuNames = {"File", "Edit", "View", "Page", "Help"};
            assertEquals(menuNames.length, root.getJMenuBar().getMenuCount());
            for (int index = 0; index < menuNames.length; index++) {
                assertEquals(menuNames[index], root.getJMenuBar().getMenu(index).getText());
            }
            assertEquals("New Notebook", newNotebook.getText());
            newNotebook.doClick();

        });
        assertTrue(created.await(5, TimeUnit.SECONDS));
        assertEquals(NotebookCover.CLAY, TiffReader.details(target).info().cover());
        SwingUtilities.invokeAndWait(() -> {
            BufferedImage first = initial.get();
            BufferedImage second = currentPage(root);
            assertNotSame(first, second);
            assertEquals(0, second.getRGB(0, 0));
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
        SwingUtilities.invokeAndWait(() -> NotebookWindow.installEditor(root, selection::get, () -> null, error::set,
                    () -> NotebookFiles.Decision.CANCEL, () -> fail("Unexpected quit")));

        clickAndWait(root, 1, "Open…");
        AtomicReference<BufferedImage> loaded = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            loaded.set(currentPage(root));
            assertEquals(7, loaded.get().getWidth());
            assertEquals(3, loaded.get().getHeight());
            assertEquals(Color.GREEN.getRGB(), loaded.get().getRGB(6, 2));
            assertNull(error.get());
        });

        selection.set(directory.resolve("missing.tif"));
        clickAndWait(root, 1, "Open…");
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

    @Test
    void saveAndSaveAsTrackOnlySuccessfulDestinations(@TempDir Path directory) throws Exception {
        Path first = directory.resolve("first.tif");
        Path second = directory.resolve("second.tiff");
        Path invalid = directory.resolve("missing/failed.tif");
        AtomicReference<Path> selection = new AtomicReference<>(first);
        AtomicReference<String> error = new AtomicReference<>();
        JRootPane root = new JRootPane();
        SwingUtilities.invokeAndWait(() -> {
            NotebookWindow.installEditor(root, () -> second, selection::get, error::set,
                    () -> NotebookFiles.Decision.CANCEL, () -> fail("Unexpected quit"));
            currentPage(root).setRGB(5, 7, Color.BLACK.getRGB());
        });
        clickAndWait(root, 2, "Save");
        byte[] original = Files.readAllBytes(first);
        selection.set(second);
        clickAndWait(root, 3, "Save As…");
        SwingUtilities.invokeAndWait(() -> currentPage(root).setRGB(6, 7, Color.BLUE.getRGB()));

        selection.set(invalid);
        clickAndWait(root, 3, "Save As…");
        assertTrue(error.get().contains("failed.tif"));
        assertEquals(0, TiffReader.open(second).page().getRGB(6, 7));
        clickAndWait(root, 2, "Save");
        assertArrayEquals(original, Files.readAllBytes(first));

        clickAndWait(root, 1, "Open…");
        SwingUtilities.invokeAndWait(() -> {
            BufferedImage reopened = currentPage(root);
            assertEquals(960, reopened.getWidth());
            assertEquals(1280, reopened.getHeight());
            assertEquals(Color.BLACK.getRGB(), reopened.getRGB(5, 7));
            assertEquals(Color.BLUE.getRGB(), reopened.getRGB(6, 7));
        });
    }

    private static void clickAndWait(JRootPane root, int index, String title) throws Exception {
        CountDownLatch finished = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            JMenu file = root.getJMenuBar().getMenu(0);
            file.addPropertyChangeListener("enabled", event -> {
                if (file.isEnabled()) {
                    finished.countDown();
                }
            });
            JMenuItem item = file.getItem(index);
            assertEquals(title, item.getText());
            item.doClick();
            assertFalse(file.isEnabled());
        });
        assertTrue(finished.await(5, TimeUnit.SECONDS));
    }

    private static BufferedImage currentPage(JRootPane root) {
        return (EditorComponents.find(root, PageCanvas.class)).page();
    }
}
