package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.NotebookCover;
import org.dustyroom.notes.be.persistence.LocalSettings;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.editor.Edt;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.dustyroom.notes.support.editor.EditorComponents.button;
import static org.dustyroom.notes.support.editor.EditorComponents.findLabel;
import static org.dustyroom.notes.support.editor.EditorComponents.layout;
import static org.dustyroom.notes.support.editor.sidebar.ThumbnailChecks.centerPixel;
import static org.junit.jupiter.api.Assertions.*;

final class HomePanelSteps {
    private final FileSession editor;
    private final Path path;
    private final Map<String, String> text;
    private HomePanel home;
    private Notebook existing;
    private boolean queueDrained;
    HomePanelSteps(FileSession editor) {
        this.editor = editor;
        path = editor.path("notebook.tiff");
        try {
            text = ROOT.jsonMap("editor/home/cards.json", String.class);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    void launch() throws Exception {
        Edt.run(() -> {
            Appearance appearance = editor.base.createAppearance();
            appearance.profile.getPreferences().put("notebookFolder", editor.directory.toString());
            NotebookScreens screens = editor.installApplication(appearance, new RecentNotebooks(editor.path("home.db")));
            editor.start(screens, new StartupFiles());
        });
        FileSession.until("Home ready", () -> {
            home = EditorComponents.find(editor.root, HomePanel.class);
            return home != null && button(home, "List").isEnabled() && editor.files.isEnabled();
        });
        Edt.run(() -> {
            home.setSize(960, 720);
            layout(home);
        });
    }

    void launchWithNotebook() throws Exception {
        ROOT.copy("home/red-ink.tif", path);
        launch();
    }

    void selectLayout(String layout) throws Exception {
        Edt.run(() -> {
            AbstractButton toggle = button(home, layout);
            assertTrue(toggle.getParent().isVisible());
            toggle.doClick(0);
        });
    }

    void assertLayout(String layout) throws Exception {
        Edt.run(() -> {
            assertTrue(button(home, layout).isSelected());
            HomeCards cards = EditorComponents.find(home, HomeCards.class);
            assertEquals(1, cards.getComponentCount());
            AbstractButton details = button(cards, "Details · " + path.getFileName());
            String expectedText = "Grid".equals(layout) ? "ⓘ Details" : "ⓘ";
            assertEquals(expectedText, details.getText());
        });
    }

    void relaunch() throws Exception {
        editor.close();
        launch();
    }

    void resetSettings() throws Exception {
        LocalSettings.reset(editor.files.profile.getDatabase(), editor.files.profile.getPreferences());
    }

    void assertMotto() throws Exception {
        Edt.run(() -> {
            JLabel title = findLabel(home, text.get("title"));
            JLabel motto = findLabel(home, text.get("motto"));
            assertNotNull(title);
            assertNotNull(motto);
            Point top = SwingUtilities.convertPoint(title, 0, 0, home);
            Point subtitle = SwingUtilities.convertPoint(motto, 0, 0, home);
            assertEquals(top.x, subtitle.x);
            assertTrue(subtitle.y >= top.y + title.getHeight());
            assertTrue(motto.getWidth() >= motto.getPreferredSize().width);
        });
    }

    void assertWelcomeActions() throws Exception {
        Edt.run(() -> {
            assertTrue(home.isVisible());
            assertEquals(3, editor.root.getJMenuBar().getMenuCount());
            assertEquals("Help", editor.root.getJMenuBar().getMenu(2).getText());
            assertFalse(editor.root.getJMenuBar().getMenu(0).getItem(2).isEnabled());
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
            assertEquals(1, editor.openDialogs);
            assertTrue(home.isVisible());
        });
    }

    void openNewNotebook() throws Exception {
        Edt.run(() -> button(home, "New Notebook").doClick(0));
    }

    void assertNewNotebookMenu() throws Exception {
        openNewNotebook();
        Edt.run(() -> {
            assertFalse(home.isVisible());
            assertEquals("Page", editor.root.getJMenuBar().getMenu(3).getText());
            assertEquals("Help", editor.root.getJMenuBar().getMenu(4).getText());
        });
    }

    void assertFirstStrokeChangesThumbnail() throws Exception {
        SidebarPreviews previews = Edt.call(() -> new SidebarPreviews(editor.root));
        previews.paintThenAwait(1);
        Edt.run(() -> {
            PageCanvas canvas = EditorComponents.find(editor.root, PageCanvas.class);
            int blank = centerPixel(previews.icon(0));

            canvas.setSize(canvas.getPreferredSize());
            canvas.setPenWidth(32);
            Point center = new Point(canvas.getWidth() / 2, canvas.getHeight() / 2);
            canvas.beginStroke(center, 1);
            canvas.endStroke(center);

            assertNotEquals(blank, centerPixel(previews.icon(0)), "First stroke on the second notebook");
        });
    }

    void returnFromBlankNotebook() throws Exception {
        Edt.run(() -> {
            button(editor.root.getContentPane(), "← Home").doClick(0);
            assertTrue(home.isVisible());
            assertFalse(Files.exists(path));
            assertFalse(Files.exists(editor.path("home.db")));
        });
    }

    void drawInNewNotebook() throws Exception {
        Edt.run(() -> {
            button(home, "New Notebook").doClick(0);
            PageCanvas canvas = EditorComponents.find(editor.root, PageCanvas.class);
            canvas.setSize(canvas.getPreferredSize());
            Point dot = new Point(10, 10);
            canvas.beginStroke(dot, 1);
            canvas.endStroke(dot);
        });
    }

    void tryReturnHome() throws Exception {
        Edt.run(() -> button(editor.root.getContentPane(), "← Home").doClick(0));
    }

    void assertEditingUnsavedInk() throws Exception {
        Edt.run(() -> {
            assertFalse(home.isVisible());
            PageCanvas page = EditorComponents.find(editor.root, PageCanvas.class);
            assertTrue(page.getNotebook().isModified());
        });
    }

    void saveToUnavailableFolderAndReturn() throws Exception {
        editor.chooseDestination("absent/first.tiff");
        editor.decision = SaveDecision.SAVE;
        Edt.run(() -> editor.files.addPropertyChangeListener("pendingSaves", event ->
                queueDrained = ((Set<?>) event.getNewValue()).isEmpty()));
        tryReturnHome();
    }

    void awaitPendingCardWithRetry() throws Exception {
        FileSession.until("First-save card with retry", () -> home.isVisible()
                && button(editor.root, "Retry save") != null && button(home, "first.tiff") != null);
        Edt.run(() -> {
            AbstractButton pending = button(home, "first.tiff");
            assertEquals("Save pending", pending.getAccessibleContext().getAccessibleDescription());
            assertFalse(button(home, "Details · first.tiff").isEnabled());
            assertFalse(button(home, "Remove notebook · first.tiff").isEnabled());
            assertTrue(button(home, "notebook.tiff").isEnabled());
        });
        assertFalse(Files.exists(editor.destination));
    }

    void openPendingThenChooseExisting() throws Exception {
        Edt.run(() -> {
            button(home, "first.tiff").doClick(0);
            assertTrue(home.isVisible());
            button(home, "notebook.tiff").doClick(0);
        });
        FileSession.until("Other notebook open", () -> !home.isVisible() && editor.files.isEnabled());
    }

    void drawInExistingNotebook() throws Exception {
        Edt.run(() -> {
            PageCanvas canvas = EditorComponents.find(editor.root, PageCanvas.class);
            canvas.setSize(canvas.getPreferredSize());
            existing = canvas.getNotebook();
            Point dot = new Point(2, 2);
            canvas.beginStroke(dot, 1);
            canvas.endStroke(dot);
            assertTrue(existing.isModified());
        });
    }

    void restoreFolderAndRetry() throws Exception {
        Files.createDirectories(editor.destination.getParent());
        Edt.run(() -> button(editor.root, "Retry save").doClick(0));
        FileSession.until("Retried save published", () -> queueDrained);
        assertEquals(1, TiffReader.details(editor.destination).getPages());
    }

    void assertExistingNotebookStillActive() throws Exception {
        Edt.run(() -> {
            assertFalse(home.isVisible());
            assertNull(button(editor.root, "Retry save"));
            assertSame(existing, EditorComponents.find(editor.root, PageCanvas.class).getNotebook());
            assertTrue(existing.isModified());
        });
    }

    void assertSavedCard() throws Exception {
        FileSession.until("Saved notebook card", () -> home.isVisible() && button(home, "List").isEnabled()
                && button(home, "Details · notebook.tiff") != null && button(home, "Details · notebook.tiff").isEnabled());
        assertEquals(NotebookCover.PAGE, TiffReader.details(path).getInfo().getCover());
    }

    void inspectGridAndSwitchToList() throws Exception {
        Edt.run(() -> {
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
        });
    }

    void saveEditedDetails() throws Exception {
        long bytes = Files.size(path);
        String fileSize = I18n.text("home.size", bytes / (1024.0 * 1024), bytes);
        FileSession.until("Size in details", () -> findLabel(home, fileSize) != null);
        Edt.run(() -> {
            Container inspector = findLabel(home, "Notebook details").getParent();
            assertNotNull(findLabel(inspector, I18n.text("home.pages", 1)));
            assertNull(findLabel(inspector, "1"));
            EditorComponents.find(home, JTextField.class).setText(text.get("edited"));
            button(home, "Plum").doClick(0);
            button(home, "Save").doClick(0);
        });
        FileSession.until("Edited title", () -> button(home, text.get("edited")) != null);
    }

    void assertSavedDetails() throws Exception {
        assertEquals(text.get("edited"), TiffReader.details(path).getInfo().getTitle());
        assertEquals(NotebookCover.PLUM, TiffReader.details(path).getInfo().getCover());
    }

    void reopenCard() throws Exception {
        Edt.run(() -> button(home, text.get("edited")).doClick(0));
        FileSession.until("Editor opens from Home", () -> !home.isVisible());
    }

    void discardReopenedEdits() throws Exception {
        Edt.run(() -> {
            PageCanvas canvas = EditorComponents.find(editor.root, PageCanvas.class);
            assertEquals(text.get("edited"), canvas.getNotebook().getInfo().getTitle());
            canvas.beginStroke(new Point(20, 20), 1);
            canvas.endStroke(new Point(20, 20));
            editor.decision = SaveDecision.DISCARD;
            button(editor.root.getContentPane(), "← Home").doClick(0);
            assertTrue(home.isVisible());
            assertTrue(button(home, "List").isSelected());
        });
    }

    byte[] savedBytes() throws Exception {
        return Files.readAllBytes(path);
    }
}
