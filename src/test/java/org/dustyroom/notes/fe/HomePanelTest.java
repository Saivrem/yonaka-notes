package org.dustyroom.notes.fe;

import org.dustyroom.notes.be.io.TiffDetails;

import java.awt.BorderLayout;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Container;
import java.awt.Component;
import java.util.List;
import java.util.UUID;
import javax.swing.AbstractButton;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTextArea;
import java.awt.event.MouseEvent;
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.models.NotebookCover;
import org.dustyroom.notes.be.persistence.RecentNotebook;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JRootPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.dustyroom.notes.support.editor.EditorComponents.button;
import static org.junit.jupiter.api.Assertions.*;

class HomePanelTest extends EditorTestBase {
    @Test
    void mottoSitsBelowTheTitleAtTheSameLeadingEdge(@TempDir Path directory) throws Exception {
        edt(() -> {
            JRootPane root = new JRootPane();
            NotebookFiles files = installEditor(root);
            try (HomePanel home = new HomePanel(files, new RecentNotebooks(directory.resolve("home.db")),
                    () -> directory, message -> fail(message))) {
                home.setSize(960, 720);
                layout(home);
                JLabel title = findLabel(home, "Yonaka Notes ・ 夜中");
                JLabel motto = findLabel(home, "もう少し書いていましょう。");
                assertNotNull(title);
                assertNotNull(motto);
                Point top = SwingUtilities.convertPoint(title, 0, 0, home);
                Point subtitle = SwingUtilities.convertPoint(motto, 0, 0, home);
                assertEquals(top.x, subtitle.x);
                assertTrue(subtitle.y >= top.y + title.getHeight());
                assertTrue(motto.getWidth() >= motto.getPreferredSize().width);
            }
            return null;
        });
    }

    private static JLabel findLabel(Container parent, String text) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JLabel label && text.equals(label.getText())) {
                return label;
            }
            if (child instanceof Container container) {
                JLabel match = findLabel(container, text);
                if (match != null) {
                    return match;
                }
            }
        }
        return null;
    }

    @Test
    void homeProtectsUnsavedInkAndReopensAnEditedNotebook(@TempDir Path directory) throws Exception {
        Path path = directory.resolve("notebook.tiff");
        AtomicInteger openRequests = new AtomicInteger();
        AtomicReference<Path> destination = new AtomicReference<>();
        AtomicReference<String> error = new AtomicReference<>();
        AtomicReference<SaveDecision> answer = new AtomicReference<>(SaveDecision.CANCEL);
        JRootPane root = new JRootPane();
        HomePanel home = edt(() -> {
            NotebookFiles files = NotebookWindow.installEditor(root, createAppearance(),
                    new RecentNotebooks(directory.resolve("home.db")), () -> {
                openRequests.incrementAndGet();
                return null;
            }, destination::get, error::set,
                    answer::get, () -> fail("Unexpected quit"));
            return NotebookWindow.installHome(root, files,
                    () -> directory, error::set);
        });
        try {
            edt(() -> {
                assertTrue(home.isVisible());
                assertEquals(3, root.getJMenuBar().getMenuCount());
                assertEquals("Help", root.getJMenuBar().getMenu(2).getText());
                assertFalse(root.getJMenuBar().getMenu(0).getItem(2).isEnabled());
                AbstractButton create = button(home, "New Notebook");
                AbstractButton browse = button(create.getParent(), "Open notebook");
                home.setSize(960, 720);
                layout(home);
                assertNotNull(create.getIcon());
                assertNotNull(browse.getIcon());
                assertTrue(browse.getText().isEmpty());
                assertEquals("Open notebook", browse.getToolTipText());
                assertEquals(create.getHeight(), browse.getHeight());
                assertEquals(browse.getHeight(), browse.getWidth());
                assertTrue(browse.getX() > create.getX() + create.getWidth());
                assertTrue(create.isFocusable());
                assertTrue(browse.isFocusable());
                browse.doClick(0);
                assertEquals(1, openRequests.get());
                assertTrue(home.isVisible());
                create.doClick(0);
                assertFalse(home.isVisible());
                assertEquals("Page", root.getJMenuBar().getMenu(3).getText());
                assertEquals("Help", root.getJMenuBar().getMenu(4).getText());
                button(root.getContentPane(), "← Home").doClick(0);
                assertTrue(home.isVisible());
                assertFalse(Files.exists(path));
                assertFalse(Files.exists(directory.resolve("home.db")));
                button(home, "New Notebook").doClick(0);
                PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
                canvas.setSize(canvas.getPreferredSize());
                Point dot = new Point(10, 10);
                canvas.beginStroke(dot, 1);
                canvas.endStroke(dot);
                button(root.getContentPane(), "← Home").doClick(0);
                assertFalse(home.isVisible());
                assertTrue(canvas.getNotebook().isModified());
                answer.set(SaveDecision.SAVE);
                button(root.getContentPane(), "← Home").doClick(0);
                assertFalse(home.isVisible());
                assertTrue(canvas.getNotebook().isModified());
                destination.set(directory.resolve("absent/file.tiff"));
                button(root.getContentPane(), "← Home").doClick(0);
                return null;
            });
            until(() -> error.get() != null);
            edt(() -> {
                assertFalse(home.isVisible());
                destination.set(path);
                button(root.getContentPane(), "← Home").doClick(0);
                return null;
            });
            until(() -> home.isVisible() && button(home, "List").isEnabled()
                    && EditorComponents.find(home, HomeCards.class).getComponentCount() == 1);
            assertEquals(NotebookCover.PAGE, TiffReader.details(path).getInfo().getCover());
            edt(() -> {
                assertEquals(path.getFileName().toString(), button(home, "notebook.tiff").getAccessibleContext().getAccessibleName());
                AbstractButton details = button(home, "Details · notebook.tiff");
                details.doClick(0);
                layout(home);
                JComponent layers = (JComponent) ((BorderLayout) home.getLayout()).getLayoutComponent(BorderLayout.CENTER);
                Container inspector = findLabel(home, "Notebook details").getParent();
                Rectangle panel = SwingUtilities.convertRectangle(inspector.getParent(), inspector.getBounds(), layers);
                Rectangle trigger = SwingUtilities.convertRectangle(details.getParent(), details.getBounds(), layers);
                assertTrue(trigger.intersects(panel));
                assertFalse(layers.isOptimizedDrawingEnabled(), "Repainting a card must account for the overlapping inspector");
                assertTrue(EditorComponents.find(home, JTextField.class).isEditable());
                button(home, "Close").doClick(0);
                button(home, "List").doClick(0);
                button(home, "Details · notebook.tiff").doClick(0);
                return null;
            });
            long bytes = Files.size(path);
            String fileSize = I18n.text("home.size", bytes / (1024.0 * 1024), bytes);
            until(() -> findLabel(home, fileSize) != null);
            edt(() -> {
                Container inspector = findLabel(home, "Notebook details").getParent();
                assertNotNull(findLabel(inspector, I18n.text("home.pages", 1)));
                assertNull(findLabel(inspector, "1"));
                EditorComponents.find(home, JTextField.class).setText("漢字");
                button(home, "Plum").doClick(0);
                button(home, "Save").doClick(0);
                return null;
            });
            until(() -> button(home, "漢字") != null);
            assertEquals("漢字", TiffReader.details(path).getInfo().getTitle());
            assertEquals(NotebookCover.PLUM, TiffReader.details(path).getInfo().getCover());
            byte[] original = Files.readAllBytes(path);
            edt(() -> {
                button(home, "漢字").doClick(0);
                return null;
            });
            until(() -> !home.isVisible());
            edt(() -> {
                PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
                assertEquals("漢字", canvas.getNotebook().getInfo().getTitle());
                canvas.beginStroke(new Point(20, 20), 1);
                canvas.endStroke(new Point(20, 20));
                answer.set(SaveDecision.DISCARD);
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

    @Test
    void detailsButtonsAlignAcrossWrappedTitlesAndUseTheirOwnNotebook() throws Exception {
        edt(() -> {
            HomeCards cards = new HomeCards();
            UUID id = UUID.randomUUID();
            RecentNotebook first = entry(id, "Short");
            RecentNotebook second = entry(id, "A notebook title that wraps in grid view");
            AtomicReference<RecentNotebook> opened = new AtomicReference<>();
            AtomicReference<RecentNotebook> inspected = new AtomicReference<>();
            cards.display(List.of(first, second), true, opened::set, inspected::set, ignored -> {}, ignored -> {});
            cards.setSize(450, 300);
            layout(cards);

            AbstractButton left = button(cards, "Details · " + first.getTitle());
            AbstractButton right = button(cards, "Details · " + second.getTitle());
            Point leftEdge = SwingUtilities.convertPoint(left, 0, left.getHeight(), cards);
            Point rightEdge = SwingUtilities.convertPoint(right, 0, right.getHeight(), cards);
            assertTrue(leftEdge.x < rightEdge.x);
            assertEquals(leftEdge.y, rightEdge.y);
            right.doClick(0);
            assertEquals(second, inspected.get());
            assertNull(opened.get());
            button(cards, first.getTitle()).doClick(0);
            assertEquals(first, opened.get());
            return null;
        });
    }

    @Test
    void bothLayoutsOfferHideFirstAndDeleteForTheSelectedCard() throws Exception {
        edt(() -> {
            HomeCards cards = new HomeCards();
            RecentNotebook first = entry(UUID.randomUUID(), "First");
            RecentNotebook second = entry(UUID.randomUUID(), "Second");
            for (boolean grid : List.of(true, false)) {
                AtomicReference<RecentNotebook> hidden = new AtomicReference<>();
                AtomicReference<RecentNotebook> deleted = new AtomicReference<>();
                cards.display(List.of(first, second), grid, ignored -> {}, ignored -> {}, hidden::set, deleted::set);
                AbstractButton button = button(cards, "Remove notebook · Second");
                JPopupMenu menu = button.getComponentPopupMenu();
                JMenuItem hide = (JMenuItem) menu.getComponent(0);
                JMenuItem delete = (JMenuItem) menu.getComponent(1);
                assertEquals("Remove from Home", hide.getText());
                assertEquals("Delete from disk…", delete.getText());
                hide.doClick(0);
                assertEquals(second, hidden.get());
                assertNull(deleted.get());
                delete.doClick(0);
                assertEquals(second, deleted.get());
                cards.setEnabled(false);
                assertFalse(button.isEnabled());
                cards.setEnabled(true);
            }
            return null;
        });
    }

    @Test
    void stationaryHoverShowsDescriptionInsideCoverAndMovementDismissesIt() throws Exception {
        AbstractButton cover = edt(() -> {
            HomeCards cards = new HomeCards();
            RecentNotebook entry = entry(UUID.randomUUID(), "Travel");
            cards.display(List.of(entry), true, ignored -> {}, ignored -> {}, ignored -> {}, ignored -> {});
            cards.setSize(150, 300);
            layout(cards);
            return button(cards, entry.getTitle());
        });
        JTextArea note = edt(() -> EditorComponents.find(cover, JTextArea.class));
        edt(() -> {
            hover(cover, MouseEvent.MOUSE_ENTERED);
            assertFalse(note.isVisible());
            return null;
        });
        until(note::isVisible);
        edt(() -> {
            assertEquals("Portable notes", note.getText());
            assertTrue(cover.contains(SwingUtilities.convertPoint(note, 0, 0, cover)));
            assertTrue(cover.contains(SwingUtilities.convertPoint(note, note.getWidth()-1, note.getHeight()-1, cover)));
            hover(cover, MouseEvent.MOUSE_MOVED);
            assertFalse(note.isVisible());
            return null;
        });
        until(note::isVisible);
        edt(() -> {
            hover(cover, MouseEvent.MOUSE_EXITED);
            assertFalse(note.isVisible());
            return null;
        });
    }

    private static void hover(AbstractButton button, int id) {
        button.dispatchEvent(new MouseEvent(button, id, System.currentTimeMillis(), 0, 20, 20, 0, false));
    }

    private static RecentNotebook entry(UUID id, String name) {
        NotebookInfo info = new NotebookInfo(id, name, "Portable notes");
        return new RecentNotebook(Path.of(name + ".tif"), id, null, new TiffDetails(info, 2), null);
    }

    private static void layout(Container parent) {
        parent.doLayout();
        for (Component child : parent.getComponents()) {
            if (child instanceof Container group) {
                layout(group);
            }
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
