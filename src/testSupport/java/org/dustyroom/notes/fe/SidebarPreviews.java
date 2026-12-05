package org.dustyroom.notes.fe;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javax.swing.Icon;
import javax.swing.JList;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.function.Executable;

import static org.dustyroom.notes.support.editor.sidebar.ThumbnailChecks.previewIcon;
import static org.junit.jupiter.api.Assertions.*;

final class SidebarPreviews {
    private final JRootPane root;
    private final PageCanvas canvas;
    private final JList<?> pages;

    SidebarPreviews(JRootPane root) {
        this.root = root;
        canvas = EditorComponents.find(root, PageCanvas.class);
        PageSidebar sidebar = EditorComponents.find(root, PageSidebar.class);
        pages = EditorComponents.find(sidebar, JList.class);
    }

    Icon icon(int index) {
        return previewIcon(pages, index);
    }

    void paint() {
        root.setSize(960, 720);
        EditorComponents.layout(root);
        BufferedImage target = new BufferedImage(canvas.getWidth(), canvas.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = target.createGraphics();
        try {
            canvas.paint(graphics);
        } finally {
            graphics.dispose();
        }
    }

    void await(int index) throws Exception {
        FileSession.until("Visible thumbnail " + (index + 1), () -> icon(index) != null);
    }

    void paintThenAwait(int count) throws Exception {
        Edt.run(this::paint);
        for (int index = 0; index < count; index++) {
            await(index);
        }
    }

    void assertWaitingForPaint() {
        int count = canvas.getNotebook().pageCount();
        assertEquals(count, pages.getModel().getSize());
        assertEquals(canvas.getNotebook().currentIndex(), pages.getSelectedIndex());
        for (int index = 0; index < count; index++) {
            assertNull(icon(index), "Thumbnail before first paint, page " + (index + 1));
        }
    }

    void changeAfterPaint(Executable change) throws Exception {
        FutureTask<Void> command = new FutureTask<>(() -> {
            Edt.run(change);
            return null;
        });
        Edt.run(() -> {
            paint();
            // First paint queues thumbnail loading. The change follows it on the EDT
            // ahead of the worker's completion, independently of decode speed.
            SwingUtilities.invokeLater(command);
        });
        command.get(10, TimeUnit.SECONDS);
    }
}
