package org.dustyroom.notes.fe;

import java.awt.Color;
import org.dustyroom.notes.be.models.Paper;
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
            for (Component child : sidebar.getComponents()) {
                if (child instanceof JButton button) {
                    append = button;
                }
            }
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
