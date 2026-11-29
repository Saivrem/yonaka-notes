package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import java.awt.Color;
import java.nio.file.Path;
import java.nio.file.Files;
import javax.imageio.ImageIO;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.junit.jupiter.api.io.TempDir;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.PrintResolution;
import org.dustyroom.notes.be.models.SheetSize;
import java.awt.Component;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PageSidebarTest {
    private PageCanvas canvas;
    private JList<?> list;
    private JButton append;
    private NotebookFiles files;
    private JLabel position;

    @Test
    void appendedSheetKeepsItsNumberAndInkAfterSavingAndReopening(@TempDir Path directory) throws Exception {
        Path target = directory.resolve("two-sheets.tif");
        Path copy = directory.resolve("copy.tif");
        AtomicReference<Path> source = new AtomicReference<>(target);
        AtomicReference<Path> destination = new AtomicReference<>(copy);
        AtomicReference<String> error = new AtomicReference<>();
        try (Notebook existing = Notebook.blank(84, 84)) {
            NotebookDocuments.save(existing, target, true);
        }

        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            files = NotebookWindow.installEditor(root, source::get, destination::get, error::set,
                    () -> NotebookFiles.Decision.CANCEL, () -> {});
            canvas = EditorComponents.find(root, PageCanvas.class);
            PageSidebar sidebar = EditorComponents.find(root, PageSidebar.class);
            list = EditorComponents.find(sidebar, JList.class);
            JPanel actions = (JPanel) EditorComponents.find(sidebar, JScrollPane.class).getViewport().getView();
            append = EditorComponents.find(actions, JButton.class);
            assertEquals("+", append.getText());
            BorderLayout layout = (BorderLayout) root.getContentPane().getLayout();
            JPanel editor = (JPanel) layout.getLayoutComponent(BorderLayout.CENTER);
            JPanel status = (JPanel) ((BorderLayout) editor.getLayout()).getLayoutComponent(BorderLayout.SOUTH);
            position = (JLabel) ((BorderLayout) status.getLayout()).getLayoutComponent(BorderLayout.EAST);
        });

        navigate(() -> files.getItem(1).doClick());
        SwingUtilities.invokeAndWait(() -> {
            assertPage(1, 1);
            drawDot(21);
        });
        navigate(append::doClick);
        SwingUtilities.invokeAndWait(() -> {
            assertPage(2, 2);
            assertTrue(canvas.notebook().isModified());
            assertCanvas(false, false);
            assertPreview(list, 0, true, false);
            assertPreview(list, 1, false, false);
            drawDot(63);
            assertPreview(list, 1, false, true);
        });
        navigate(() -> list.setSelectedIndex(0));
        SwingUtilities.invokeAndWait(() -> {
            assertPage(1, 2);
            assertCanvas(true, false);
            assertPreview(list, 0, true, false);
            assertPreview(list, 1, false, true);
        });
        navigate(() -> list.setSelectedIndex(1));
        SwingUtilities.invokeAndWait(() -> {
            assertPage(2, 2);
            assertCanvas(false, true);
        });
        navigate(() -> files.getItem(2).doClick());
        navigate(() -> list.setSelectedIndex(0));
        navigate(() -> files.getItem(1).doClick());
        SwingUtilities.invokeAndWait(() -> {
            assertFalse(canvas.notebook().isModified());
            assertPage(2, 2);
            assertCanvas(false, true);
            assertPreview(list, 0, true, false);
            assertPreview(list, 1, false, true);
        });

        navigate(() -> list.setSelectedIndex(0));
        destination.set(null);
        SwingUtilities.invokeAndWait(() -> files.getItem(3).doClick());
        destination.set(directory.resolve("missing/failed.tif"));
        navigate(() -> files.getItem(3).doClick());
        assertTrue(error.get().contains("failed.tif"));
        navigate(() -> files.getItem(1).doClick());
        SwingUtilities.invokeAndWait(() -> assertPage(2, 2));

        destination.set(copy);
        navigate(() -> files.getItem(3).doClick());
        UUID originalId = TiffReader.details(target).info().id();
        UUID copyId = TiffReader.details(copy).info().id();
        assertNotEquals(originalId, copyId);
        source.set(copy);
        navigate(() -> files.getItem(1).doClick());
        SwingUtilities.invokeAndWait(() -> assertPage(2, 2));
        navigate(() -> list.setSelectedIndex(0));
        navigate(() -> files.getItem(2).doClick());

        source.set(Files.move(target, directory.resolve("renamed.tif")));
        navigate(() -> files.getItem(1).doClick());
        SwingUtilities.invokeAndWait(() -> assertPage(2, 2));
        Path renamed = source.get();
        source.set(copy);
        navigate(() -> files.getItem(1).doClick());
        SwingUtilities.invokeAndWait(() -> assertPage(1, 2));

        try (Notebook shortened = Notebook.blank(84, 84)) {
            shortened.setId(originalId);
            NotebookDocuments.save(shortened, renamed, false);
        }
        source.set(renamed);
        navigate(() -> files.getItem(1).doClick());
        SwingUtilities.invokeAndWait(() -> assertPage(1, 1));
    }

    @Test
    void trashTargetsItsThumbnailAndMenuTargetsTheActiveSheet() throws Exception {
        JRootPane root = new JRootPane();
        SwingUtilities.invokeAndWait(() -> {
            files = NotebookWindow.installEditor(root);
            canvas = EditorComponents.find(root, PageCanvas.class);
            list = EditorComponents.find(root, JList.class);
            assertFalse(deleteItem(root).isEnabled());
        });
        navigate(() -> files.changePaper(Paper.DOTS));
        navigate(files::appendPage);
        navigate(() -> files.changePaper(Paper.GRID));
        navigate(files::appendPage);
        SwingUtilities.invokeAndWait(() -> assertEquals(2, canvas.notebook().currentIndex()));
        navigate(() -> clickTrash(0));
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(2, list.getModel().getSize());
            assertEquals(Paper.GRID, canvas.notebook().paper(0));
            assertEquals(Paper.PLAIN, canvas.notebook().paper(1));
            assertEquals(0, list.getSelectedIndex());
        });
        navigate(() -> deleteItem(root).doClick());
        SwingUtilities.invokeAndWait(() -> {
            clickTrash(0);
            assertEquals(1, list.getModel().getSize());
            assertEquals(Paper.PLAIN, canvas.notebook().paper(0));
            assertFalse(deleteItem(root).isEnabled());
        });
        navigate(() -> root.getJMenuBar().getMenu(1).getItem(0).doClick());
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(Paper.GRID, canvas.notebook().paper(0));
            assertTrue(deleteItem(root).isEnabled());
        });
        navigate(() -> root.getJMenuBar().getMenu(1).getItem(0).doClick());
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(3, list.getModel().getSize());
            assertEquals(0, list.getSelectedIndex());
            assertEquals(Paper.DOTS, canvas.notebook().paper(0));
            canvas.notebook().close();
        });
    }

    private JMenuItem deleteItem(JRootPane root) {
        JMenu menu = root.getJMenuBar().getMenu(3);
        JMenuItem item = menu.getItem(menu.getItemCount() - 1);
        assertEquals("Delete Page", item.getText());
        return item;
    }

    private void clickTrash(int index) {
        list.setSize(list.getPreferredSize());
        Rectangle cell = list.getCellBounds(index, index);
        for (int type : new int[]{MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED}) {
            list.dispatchEvent(new MouseEvent(list, type, 0, 0, cell.x + cell.width - 14, cell.y + cell.height - 14,
                    1, false, MouseEvent.BUTTON1));
        }
    }

    private void assertPage(int number, int count) {
        assertEquals(count, list.getModel().getSize());
        assertEquals(count, canvas.notebook().pageCount());
        assertEquals(number, list.getSelectedValue());
        assertEquals(number - 1, canvas.notebook().currentIndex());
        assertEquals("Page %d / %d".formatted(number, count), position.getText());
    }

    private void drawDot(int x) {
        canvas.setSize(canvas.getPreferredSize());
        canvas.setPenWidth(5);
        for (int type : new int[]{MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED}) {
            canvas.dispatchEvent(new MouseEvent(canvas, type, 0, 0, x, 42, 1, false, MouseEvent.BUTTON1));
        }
    }

    private void assertCanvas(boolean left, boolean right) {
        assertEquals(left ? Color.BLACK.getRGB() : 0, canvas.page().getRGB(42, 84));
        assertEquals(right ? Color.BLACK.getRGB() : 0, canvas.page().getRGB(126, 84));
    }

    @Test
    void applyButtonChangesExistingAndFutureSheetsWhileAllowingIndividualOverrides() throws Exception {
        JRootPane root = new JRootPane();
        SwingUtilities.invokeAndWait(() -> {
            files = NotebookWindow.installEditor(root);
            canvas = EditorComponents.find(root, PageCanvas.class);
        });
        navigate(files::appendPage);
        navigate(() -> files.changePaper(Paper.GRID));
        SwingUtilities.invokeAndWait(() -> {
            InkColorControlsTest.button(root, "Apply to notebook").doClick();
        });
        navigate(() -> files.changePaper(Paper.PLAIN));
        navigate(files::appendPage);
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(Paper.GRID, canvas.notebook().paper(0));
            assertEquals(Paper.PLAIN, canvas.notebook().paper(1));
            assertEquals(Paper.GRID, canvas.notebook().paper(2));
        });
    }

    @Test
    void imagePageKeepsOriginalPixelsAndHalfUnitDimensions(@TempDir Path directory) throws Exception {
        Path source = directory.resolve("stamp.png");
        BufferedImage stamp = new BufferedImage(7, 3, BufferedImage.TYPE_INT_ARGB);
        stamp.setRGB(6, 2, Color.BLUE.getRGB());
        ImageIO.write(stamp, "PNG", source.toFile());
        Path damaged = Files.writeString(directory.resolve("damaged.png"), "invalid");
        Path target = directory.resolve("notebook.tif");
        JRootPane root = new JRootPane();
        java.util.List<String> errors = new java.util.ArrayList<>();
        SwingUtilities.invokeAndWait(() -> {
            files = NotebookWindow.installEditor(root, () -> null, () -> target, errors::add,
                    () -> NotebookFiles.Decision.CANCEL, () -> {});
            canvas = EditorComponents.find(root, PageCanvas.class);
            files.appendImage(null);
            assertFalse(canvas.notebook().isModified());
        });
        navigate(() -> files.appendImage(damaged));
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(1, errors.size());
            assertEquals(1, canvas.notebook().pageCount());
            assertFalse(canvas.notebook().isModified());
        });
        navigate(() -> files.appendImage(source));
        SwingUtilities.invokeAndWait(() -> {
            Notebook notebook = canvas.notebook();
            assertEquals(1, notebook.currentIndex());
            assertEquals(2, notebook.pageCount());
            assertEquals(Paper.IMAGE, notebook.paper(1));
            assertEquals(Paper.PLAIN, notebook.defaultPaper());
            assertEquals(0, canvas.page().getRGB(6, 2));
            assertEquals(Color.BLUE.getRGB(), notebook.cachedBackground(1).getRGB(6, 2));
            assertEquals(Color.WHITE.getRGB(), notebook.cachedBackground(1).getRGB(0, 0));
            PageWorkspace workspace = EditorComponents.find(root, PageWorkspace.class);
            workspace.setZoom(PageWorkspace.Mode.MANUAL, 200);
            workspace.setSize(100, 100);
            workspace.doLayout();
            assertEquals(7, canvas.getWidth());
            assertEquals(3, canvas.getHeight());
        });
        navigate(files::appendPage);
        Files.delete(source);
        NotebookDocuments.save(canvas.notebook(), target, false);
        try (Notebook reopened = TiffReader.open(target)) {
            assertEquals(3, reopened.pageCount());
            reopened.select(1);
            assertEquals(2, reopened.density(1));
            assertEquals(7, reopened.page().getWidth());
            assertEquals(3, reopened.page().getHeight());
            assertEquals(Color.BLUE.getRGB(), reopened.cachedBackground(1).getRGB(6, 2));
            reopened.select(2);
            assertEquals(Paper.PLAIN, reopened.paper(2));
            assertEquals(7, reopened.page().getWidth());
            assertEquals(3, reopened.page().getHeight());
        }
    }

    @Test
    void appendsCurrentPaperOverrideAndKeepsTheNotebookDefault() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            files = NotebookWindow.installEditor(root);
            canvas = EditorComponents.find(root, PageCanvas.class);
        });
        navigate(() -> files.changePaper(Paper.DOTS));
        navigate(() -> files.appendPage(true));
        navigate(() -> files.changePaper(Paper.GRID));
        navigate(files::appendPage);
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(Paper.DOTS, canvas.notebook().paper(0));
            assertEquals(Paper.GRID, canvas.notebook().paper(1));
            assertEquals(Paper.PLAIN, canvas.notebook().paper(2));
        });
    }

    @Test
    void sizedSheetBecomesActiveAndPlusInheritsItsPrintSize() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            files = NotebookWindow.installEditor(root);
            canvas = EditorComponents.find(root, PageCanvas.class);
            files.appendSizedPage(null);
            assertEquals(1, canvas.notebook().pageCount());
        });
        navigate(() -> files.appendSizedPage(SheetSize.millimetres(25.4, 50.8, 150)));
        navigate(files::appendPage);
        SwingUtilities.invokeAndWait(() -> {
            Notebook notebook = canvas.notebook();
            assertEquals(2, notebook.currentIndex());
            assertNull(notebook.resolution(0));
            assertEquals(PrintResolution.dpi(150), notebook.resolution(1));
            assertEquals(PrintResolution.dpi(150), notebook.resolution(2));
            assertEquals(150, canvas.page().getWidth());
            assertEquals(300, canvas.page().getHeight());
        });
    }

    private static <T> void assertPreview(JList<T> pages, int index, boolean left, boolean right) {
        Component cell = pages.getCellRenderer().getListCellRendererComponent(pages, pages.getModel().getElementAt(index),
                index, pages.isSelectedIndex(index), false);
        JLabel thumbnail = (JLabel) cell;
        assertEquals(Integer.toString(index + 1), thumbnail.getText());
        BufferedImage image = (BufferedImage) ((ImageIcon) thumbnail.getIcon()).getImage();
        assertEquals(left ? Color.BLACK.getRGB() : Color.WHITE.getRGB(), image.getRGB(21, 42));
        assertEquals(right ? Color.BLACK.getRGB() : Color.WHITE.getRGB(), image.getRGB(63, 42));
    }

    private void navigate(Runnable action) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            files.addPropertyChangeListener("enabled", event -> {
                if (files.isEnabled()) {
                    done.countDown();
                }
            });
            action.run();
        });
        assertTrue(done.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> assertTrue(files.isEnabled()));
    }
}
