package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import org.dustyroom.notes.be.models.Paper;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.be.persistence.NotebookDraft;
import org.dustyroom.notes.be.utils.RasterImages;
import java.awt.image.MultiResolutionImage;
import javax.swing.ImageIcon;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class NotebookWindowTest extends EditorTestBase {
    @Test
    void aboutIncludesTheAuthorLicenseAndBuildVersion() {
        String about = NotebookWindow.aboutText();
        assertTrue(about.contains("Author: Denys Sheviakov"));
        assertTrue(about.contains("License: GNU General Public License v3"));
        assertTrue(about.contains("FlatLaf, Stylus, SQLite JDBC and Gson"));
        assertTrue(about.matches("(?s).*Version [0-9]+\\.[0-9]+\\.[0-9]+.*"));
    }

    @Test
    void onlyTheMacAppLauncherUsesTheBundleDockIcon() {
        assertTrue(NotebookWindow.usesBundleDockIcon(true, "/Applications/Yonaka Notes.app/Contents/MacOS/Yonaka Notes"));
        assertFalse(NotebookWindow.usesBundleDockIcon(true, null));
        assertFalse(NotebookWindow.usesBundleDockIcon(false, "Yonaka Notes.exe"));
        assertFalse(NotebookWindow.usesBundleDockIcon(false, null));
    }

    @Test
    void shouldLoadAboutIconAtDialogSize() {
        ImageIcon icon = NotebookWindow.applicationIcon(64);
        assertEquals(64, icon.getIconWidth());
        assertEquals(64, icon.getIconHeight());
        MultiResolutionImage image = assertInstanceOf(MultiResolutionImage.class, icon.getImage());
        assertEquals(128, new ImageIcon(image.getResolutionVariant(128, 128)).getIconWidth());
    }

    @Test
    void newNotebookMenuReplacesTheDisplayedPage() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            installEditor(root);
            BufferedImage first = currentPage(root);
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

            BufferedImage second = currentPage(root);
            assertNotSame(first, second);
            assertEquals(0, second.getRGB(0, 0));
            assertEquals(Color.BLACK.getRGB(), first.getRGB(0, 0));
        });
    }

    @Test
    void openMenuLoadsAPageAndKeepsItAfterFailureOrCancellation(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("selected.TIF");
        installLegacyNotebook(file, Paper.RULED);
        AtomicReference<Path> selection = new AtomicReference<>(file);
        AtomicReference<String> error = new AtomicReference<>();
        JRootPane root = new JRootPane();
        SwingUtilities.invokeAndWait(() -> installEditor(root, selection::get, () -> null, error::set,
                    () -> NotebookFiles.Decision.CANCEL, () -> fail("Unexpected quit")));

        clickAndWait(root, 1, "Open…");
        AtomicReference<BufferedImage> loaded = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            loaded.set(currentPage(root));
            assertEquals(Paper.RULED, EditorComponents.find(root, PageCanvas.class).notebook().defaultPaper());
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
    void opensExternalFileAfterStartupDraftCheck(@TempDir Path directory) throws Exception {
        Path path = directory.resolve("夜 notes.TIFF");
        ImageIO.write(RasterImages.filled(7, 3, Color.GREEN), "TIFF", path.toFile());
        CountDownLatch opened = new CountDownLatch(1);
        JRootPane root = new JRootPane();
        try (NotebookDraft draft = new NotebookDraft(directory)) {
            SwingUtilities.invokeAndWait(() -> {
                NotebookFiles files = installEditor(root, () -> fail("Unexpected chooser"),
                        () -> null, message -> fail(message), () -> NotebookFiles.Decision.CANCEL, () -> {});
                files.addPropertyChangeListener("documentOpened", event -> {
                    assertEquals(path, ((NotebookFiles.Document) event.getNewValue()).path());
                    opened.countDown();
                });
                files.startDraft(draft);
                assertFalse(files.isEnabled());
                files.requestOpen(path);
            });
            assertTrue(opened.await(10, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> assertEquals(Color.GREEN.getRGB(), currentPage(root).getRGB(6, 2)));
        }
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
            installEditor(root, () -> second, selection::get, error::set,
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

    @Test
    void unavailablePositionDatabaseStillAllowsSavingAndOpening(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("saved.tif");
        RecentNotebooks unavailable = new RecentNotebooks(directory);
        AtomicReference<String> warning = new AtomicReference<>();
        JRootPane root = new JRootPane();
        SwingUtilities.invokeAndWait(() -> NotebookWindow.installEditor(root, appearance(), unavailable,
                () -> file, () -> file, warning::set, () -> NotebookFiles.Decision.CANCEL, () -> {}));

        clickAndWait(root, 2, "Save");
        assertTrue(Files.isRegularFile(file));
        SwingUtilities.invokeAndWait(() -> assertTrue(warning.get().contains("Saved saved.tif")));
        warning.set(null);
        clickAndWait(root, 1, "Open…");
        SwingUtilities.invokeAndWait(() -> {
            assertNull(warning.get());
            assertEquals(0, EditorComponents.find(root, PageCanvas.class).notebook().currentIndex());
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
