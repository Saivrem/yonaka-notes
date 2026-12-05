package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Container;
import java.awt.Graphics2D;
import java.nio.file.Path;
import java.nio.file.Files;
import javax.imageio.ImageIO;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.editor.EditorComponents;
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

class PageSidebarTest extends EditorTestBase {
    private PageCanvas canvas;
    private JList<?> list;
    private JButton append;
    private NotebookFiles files;
    private JLabel position;

    @Test
    void thinLineSurvivesReductionOnTheActiveAndAnUncachedTiffPage(@TempDir Path directory) throws Exception {
        Path path = directory.resolve("thin-lines.tif");
        JRootPane root = new JRootPane();
        try (Notebook book = Notebook.blank(420, 420)) {
            book.append();
            book.append();
            Graphics2D ink = book.getPage().createGraphics();
            try {
                ink.setColor(Color.BLACK);
                ink.fillRect(40, 101, 740, 2);
            } finally {
                ink.dispose();
            }
            SwingUtilities.invokeAndWait(() -> {
                files = installEditor(root);
                canvas = EditorComponents.find(root, PageCanvas.class);
                list = EditorComponents.find(root, JList.class);
                canvas.showNotebook(book);
                checkThinLine(previewIcon(list, 2));
            });
            NotebookDocuments.save(book, path, true);
        }

        try (Notebook reopened = TiffReader.open(path)) {
            assertNull(reopened.cachedPage(2));
            SwingUtilities.invokeAndWait(() -> {
                canvas.showNotebook(reopened);
                root.setSize(960, 720);
                layout(root);
                assertTrue(list.getLastVisibleIndex() >= 2);
            });
            AtomicReference<Icon> icon = new AtomicReference<>();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (icon.get() == null && System.nanoTime() < deadline) {
                SwingUtilities.invokeAndWait(() -> icon.set(previewIcon(list, 2)));
                if (icon.get() == null) {
                    Thread.sleep(20);
                }
            }
            assertNotNull(icon.get());
            SwingUtilities.invokeAndWait(() -> checkThinLine(icon.get()));
            assertNull(reopened.cachedPage(2));
        }
    }

    private static void checkThinLine(Icon icon) {
        Object previous = UIManager.get("Notes.darkPaper");
        try {
            for (Color paper : new Color[]{null, new Color(14, 17, 23)}) {
                UIManager.put("Notes.darkPaper", paper);
                for (int scale : new int[]{1, 2}) {
                    BufferedImage image = render(icon, scale);
                    int blank = image.getRGB(0, 0) & 255;
                    for (int x = 5 * scale; x < 77 * scale; x++) {
                        int stroke = image.getRGB(x, 10 * scale) & 255;
                        assertTrue(Math.abs(blank - stroke) >= 30, "Missing line at x=" + x);
                    }
                }
            }
        } finally {
            UIManager.put("Notes.darkPaper", previous);
        }
    }

    private static void layout(Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) {
            if (child instanceof Container group) {
                layout(group);
            }
        }
    }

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
            files = installEditor(root, source::get, destination::get, error::set,
                    () -> SaveDecision.CANCEL, () -> {});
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
            assertTrue(canvas.getNotebook().isModified());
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
            assertFalse(canvas.getNotebook().isModified());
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
        UUID originalId = TiffReader.details(target).getInfo().getId();
        UUID copyId = TiffReader.details(copy).getInfo().getId();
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
            files = installEditor(root);
            canvas = EditorComponents.find(root, PageCanvas.class);
            list = EditorComponents.find(root, JList.class);
            assertFalse(deleteItem(root).isEnabled());
        });
        navigate(() -> files.changePaper(Paper.DOTS));
        navigate(files::appendPage);
        navigate(() -> files.changePaper(Paper.GRID));
        navigate(files::appendPage);
        SwingUtilities.invokeAndWait(() -> assertEquals(2, canvas.getNotebook().currentIndex()));
        navigate(() -> clickTrash(0));
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(2, list.getModel().getSize());
            assertEquals(Paper.GRID, canvas.getNotebook().paper(0));
            assertEquals(Paper.PLAIN, canvas.getNotebook().paper(1));
            assertEquals(0, list.getSelectedIndex());
        });
        navigate(() -> deleteItem(root).doClick());
        SwingUtilities.invokeAndWait(() -> {
            clickTrash(0);
            assertEquals(1, list.getModel().getSize());
            assertEquals(Paper.PLAIN, canvas.getNotebook().paper(0));
            assertFalse(deleteItem(root).isEnabled());
        });
        navigate(() -> root.getJMenuBar().getMenu(1).getItem(0).doClick());
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(Paper.GRID, canvas.getNotebook().paper(0));
            assertTrue(deleteItem(root).isEnabled());
        });
        navigate(() -> root.getJMenuBar().getMenu(1).getItem(0).doClick());
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(3, list.getModel().getSize());
            assertEquals(0, list.getSelectedIndex());
            assertEquals(Paper.DOTS, canvas.getNotebook().paper(0));
            canvas.getNotebook().close();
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
        assertEquals(count, canvas.getNotebook().pageCount());
        assertEquals(number, list.getSelectedValue());
        assertEquals(number - 1, canvas.getNotebook().currentIndex());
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
            files = installEditor(root);
            canvas = EditorComponents.find(root, PageCanvas.class);
        });
        navigate(files::appendPage);
        navigate(() -> files.changePaper(Paper.GRID));
        SwingUtilities.invokeAndWait(() -> {
            EditorComponents.button(root, "Apply to notebook").doClick();
        });
        navigate(() -> files.changePaper(Paper.PLAIN));
        navigate(files::appendPage);
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(Paper.GRID, canvas.getNotebook().paper(0));
            assertEquals(Paper.PLAIN, canvas.getNotebook().paper(1));
            assertEquals(Paper.GRID, canvas.getNotebook().paper(2));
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
            files = installEditor(root, () -> null, () -> target, errors::add,
                    () -> SaveDecision.CANCEL, () -> {});
            canvas = EditorComponents.find(root, PageCanvas.class);
            files.appendImage(null);
            assertFalse(canvas.getNotebook().isModified());
        });
        navigate(() -> files.appendImage(damaged));
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(1, errors.size());
            assertEquals(1, canvas.getNotebook().pageCount());
            assertFalse(canvas.getNotebook().isModified());
        });
        navigate(() -> files.appendImage(source));
        SwingUtilities.invokeAndWait(() -> {
            Notebook notebook = canvas.getNotebook();
            assertEquals(1, notebook.currentIndex());
            assertEquals(2, notebook.pageCount());
            assertEquals(Paper.IMAGE, notebook.paper(1));
            assertEquals(Paper.PLAIN, notebook.getDefaultPaper());
            assertEquals(0, canvas.page().getRGB(6, 2));
            assertEquals(Color.BLUE.getRGB(), notebook.cachedBackground(1).getRGB(6, 2));
            assertEquals(Color.WHITE.getRGB(), notebook.cachedBackground(1).getRGB(0, 0));
            PageWorkspace workspace = EditorComponents.find(root, PageWorkspace.class);
            workspace.setZoom(ZoomMode.MANUAL, 200);
            workspace.setSize(100, 100);
            workspace.doLayout();
            assertEquals(7, canvas.getWidth());
            assertEquals(3, canvas.getHeight());
        });
        navigate(files::appendPage);
        Files.delete(source);
        NotebookDocuments.save(canvas.getNotebook(), target, false);
        try (Notebook reopened = TiffReader.open(target)) {
            assertEquals(3, reopened.pageCount());
            reopened.select(1);
            assertEquals(2, reopened.density(1));
            assertEquals(7, reopened.getPage().getWidth());
            assertEquals(3, reopened.getPage().getHeight());
            assertEquals(Color.BLUE.getRGB(), reopened.cachedBackground(1).getRGB(6, 2));
            reopened.select(2);
            assertEquals(Paper.PLAIN, reopened.paper(2));
            assertEquals(7, reopened.getPage().getWidth());
            assertEquals(3, reopened.getPage().getHeight());
        }
    }

    @Test
    void appendsCurrentPaperOverrideAndKeepsTheNotebookDefault() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            files = installEditor(root);
            canvas = EditorComponents.find(root, PageCanvas.class);
        });
        navigate(() -> files.changePaper(Paper.DOTS));
        navigate(() -> files.appendPage(true));
        navigate(() -> files.changePaper(Paper.GRID));
        navigate(files::appendPage);
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(Paper.DOTS, canvas.getNotebook().paper(0));
            assertEquals(Paper.GRID, canvas.getNotebook().paper(1));
            assertEquals(Paper.PLAIN, canvas.getNotebook().paper(2));
        });
    }

    @Test
    void sizedSheetBecomesActiveAndPlusInheritsItsPrintSize() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            files = installEditor(root);
            canvas = EditorComponents.find(root, PageCanvas.class);
            files.appendSizedPage(null);
            assertEquals(1, canvas.getNotebook().pageCount());
        });
        navigate(() -> files.appendSizedPage(SheetSize.millimetres(25.4, 50.8, 150)));
        navigate(files::appendPage);
        SwingUtilities.invokeAndWait(() -> {
            Notebook notebook = canvas.getNotebook();
            assertEquals(2, notebook.currentIndex());
            assertNull(notebook.resolution(0));
            assertEquals(PrintResolution.dpi(150), notebook.resolution(1));
            assertEquals(PrintResolution.dpi(150), notebook.resolution(2));
            assertEquals(150, canvas.page().getWidth());
            assertEquals(300, canvas.page().getHeight());
        });
    }

    private static <T> void assertPreview(JList<T> pages, int index, boolean left, boolean right) {
        BufferedImage image = render(previewIcon(pages, index), 1);
        assertEquals(left ? Color.BLACK.getRGB() : Color.WHITE.getRGB(), image.getRGB(21, 42));
        assertEquals(right ? Color.BLACK.getRGB() : Color.WHITE.getRGB(), image.getRGB(63, 42));
    }

    private static <T> Icon previewIcon(JList<T> pages, int index) {
        Component cell = pages.getCellRenderer().getListCellRendererComponent(pages, pages.getModel().getElementAt(index),
                index, pages.isSelectedIndex(index), false);
        JLabel thumbnail = (JLabel) cell;
        assertEquals(Integer.toString(index + 1), thumbnail.getText());
        return thumbnail.getIcon();
    }

    private static BufferedImage render(Icon icon, int scale) {
        BufferedImage image = new BufferedImage(icon.getIconWidth() * scale, icon.getIconHeight() * scale,
                BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.scale(scale, scale);
            icon.paintIcon(null, graphics, 0, 0);
        } finally {
            graphics.dispose();
        }
        return image;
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
