package org.dustyroom.notes.fe;

import java.awt.Point;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JList;
import javax.swing.JRootPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.dustyroom.notes.fe.InkColorControlsTest.button;
import static org.junit.jupiter.api.Assertions.*;

class HomePanelTest {
    @Test
    void homeProtectsUnsavedInkAndReopensAnEditedNotebook(@TempDir Path directory) throws Exception {
        Path path = directory.resolve("notebook.tiff");
        AtomicReference<Path> destination = new AtomicReference<>();
        AtomicReference<String> error = new AtomicReference<>();
        AtomicReference<NotebookFiles.Decision> answer = new AtomicReference<>(NotebookFiles.Decision.CANCEL);
        JRootPane root = new JRootPane();
        HomePanel home = edt(() -> {
            NotebookFiles files = NotebookWindow.installEditor(root, () -> null, destination::get, error::set,
                    answer::get, () -> fail("Unexpected quit"));
            return NotebookWindow.installHome(root, files, new RecentNotebooks(directory.resolve("home.db")),
                    () -> null, error::set);
        });
        try {
            edt(() -> {
                assertTrue(home.isVisible());
                assertFalse(root.getJMenuBar().getMenu(0).getItem(2).isEnabled());
                button(home, "New Notebook").doClick(0);
                assertFalse(home.isVisible());
                PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
                canvas.setSize(canvas.getPreferredSize());
                Point dot = new Point(10, 10);
                canvas.beginStroke(dot, 1);
                canvas.endStroke(dot);
                button(root.getContentPane(), "← Home").doClick(0);
                assertFalse(home.isVisible());
                answer.set(NotebookFiles.Decision.SAVE);
                button(root.getContentPane(), "← Home").doClick(0);
                assertFalse(home.isVisible());
                destination.set(directory.resolve("absent/file.tif"));
                button(root.getContentPane(), "← Home").doClick(0);
                return null;
            });
            until(() -> error.get() != null);
            edt(() -> {
                assertFalse(home.isVisible());
                assertTrue(EditorComponents.find(root, PageCanvas.class).notebook().isModified());
                destination.set(path);
                button(root.getContentPane(), "← Home").doClick(0);
                return null;
            });
            until(() -> home.isVisible() && button(home, "List").isEnabled()
                    && EditorComponents.find(home, JList.class).getModel().getSize() == 1);
            edt(() -> {
                button(home, "List").doClick(0);
                EditorComponents.find(home, JTextField.class).setText("漢字");
                button(home, "Save").doClick(0);
                return null;
            });
            until(() -> button(home, "Open notebook").isEnabled());
            assertEquals("漢字", TiffReader.details(path).info().title());
            byte[] original = Files.readAllBytes(path);
            edt(() -> {
                button(home, "Open notebook").doClick(0);
                return null;
            });
            until(() -> !home.isVisible());
            edt(() -> {
                PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
                assertEquals("漢字", canvas.notebook().info().title());
                canvas.beginStroke(new Point(20, 20), 1);
                canvas.endStroke(new Point(20, 20));
                answer.set(NotebookFiles.Decision.DISCARD);
                button(root.getContentPane(), "← Home").doClick(0);
                assertTrue(home.isVisible());
                assertTrue(button(home, "List").isSelected());
                return null;
            });
            assertArrayEquals(original, Files.readAllBytes(path));
        } finally {
            home.close();
        }
    }

    private static <T> T edt(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    private static void until(Callable<Boolean> check) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!edt(check)) {
            assertTrue(System.nanoTime() < deadline, "Timed out waiting for Home");
            Thread.sleep(20);
        }
    }
}
