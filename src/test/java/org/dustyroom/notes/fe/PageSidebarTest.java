package org.dustyroom.notes.fe;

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
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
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

    @Test
    void appendingAndSwitchingPagesKeepsInkAndPreviewInSync() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            files = NotebookWindow.installEditor(root);
            canvas = EditorComponents.find(root, PageCanvas.class);
            canvas.setSize(canvas.getPreferredSize());
            PageSidebar sidebar = EditorComponents.find(root, PageSidebar.class);
            list = EditorComponents.find(sidebar, JList.class);
            JPanel actions = (JPanel) ((java.awt.BorderLayout) sidebar.getLayout()).getLayoutComponent(java.awt.BorderLayout.SOUTH);
            append = EditorComponents.find(actions, JButton.class);
            assertEquals("+", append.getText());
            assertEquals(0, list.getSelectedIndex());
        });

        navigate(() -> append.doClick());
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(2, list.getModel().getSize());
            assertEquals(1, list.getSelectedIndex());
            assertTrue(canvas.notebook().isModified());
            canvas.setPenWidth(32);
            for (int type : new int[]{MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED}) {
                canvas.dispatchEvent(new MouseEvent(canvas, type, 0, 0, 240, 320, 1, false, MouseEvent.BUTTON1));
            }
            ImageIcon preview = preview(list);
            BufferedImage thumb = (BufferedImage) preview.getImage();
            assertEquals(Color.BLACK.getRGB(), thumb.getRGB(thumb.getWidth() / 2, thumb.getHeight() / 2));
        });
        navigate(() -> list.setSelectedIndex(0));
        SwingUtilities.invokeAndWait(() -> assertEquals(0, canvas.page().getRGB(480, 640)));
        navigate(() -> list.setSelectedIndex(1));
        SwingUtilities.invokeAndWait(() -> assertEquals(Color.BLACK.getRGB(), canvas.page().getRGB(480, 640)));
    }

    @Test
    void applyButtonChangesExistingAndFutureSheetsWhileAllowingIndividualOverrides() throws Exception {
        JRootPane root = new JRootPane();
        SwingUtilities.invokeAndWait(() -> {
            files = NotebookWindow.installEditor(root);
            canvas = EditorComponents.find(root, PageCanvas.class);
        });
        navigate(files::appendPage);
        SwingUtilities.invokeAndWait(() -> files.changePaper(Paper.GRID));
        SwingUtilities.invokeAndWait(() -> {
            PenToolbar toolbar = EditorComponents.find(root, PenToolbar.class);
            JPanel row = (JPanel) ((java.awt.BorderLayout) toolbar.getLayout()).getLayoutComponent(java.awt.BorderLayout.SOUTH);
            for (Component control : row.getComponents()) {
                if (control instanceof JButton button && "Apply to notebook".equals(button.getText())) {
                    button.doClick();
                    return;
                }
            }
            fail("Missing Apply to notebook button");
        });
        SwingUtilities.invokeAndWait(() -> files.changePaper(Paper.PLAIN));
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
            files.changePaper(Paper.DOTS);
        });
        navigate(() -> files.appendPage(true));
        SwingUtilities.invokeAndWait(() -> files.changePaper(Paper.GRID));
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

    private <T> ImageIcon preview(JList<T> pages) {
        Component cell = pages.getCellRenderer().getListCellRendererComponent(pages, pages.getSelectedValue(),
                pages.getSelectedIndex(), true, false);
        return (ImageIcon) ((JLabel) cell).getIcon();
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
