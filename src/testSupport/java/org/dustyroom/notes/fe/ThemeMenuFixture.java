package org.dustyroom.notes.fe;

import java.beans.PropertyChangeListener;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import javax.swing.JMenu;
import javax.swing.JRootPane;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.support.FixtureFiles;
import org.dustyroom.notes.support.editor.ThemeState;
import org.dustyroom.notes.support.editor.Edt;
import org.dustyroom.notes.support.editor.EditorComponents;

import static org.junit.jupiter.api.Assertions.*;

final class ThemeMenuFixture implements AutoCloseable {
    private final NotebookProfile profile;
    private final LookAndFeel previous;
    private final Appearance appearance;
    private final Map<String, ThemeState> expected;
    private final CountDownLatch detected = new CountDownLatch(1);
    private final CountDownLatch applied = new CountDownLatch(1);
    private final PropertyChangeListener listener = event -> {
        if ("lookAndFeel".equals(event.getPropertyName()) && UIManager.getColor("Notes.darkPaper") != null) {
            applied.countDown();
        }
    };
    private JMenu menu;
    private Notebook book;

    ThemeMenuFixture(NotebookProfile profile, boolean desktopDark) throws Exception {
        this.profile = profile;
        previous = Edt.call(UIManager::getLookAndFeel);
        expected = FixtureFiles.ROOT.jsonMap("theme/states.json", ThemeState.class);
        appearance = new Appearance(profile, () -> {
            if (!SwingUtilities.isEventDispatchThread()) {
                detected.countDown();
            }
            return desktopDark;
        });
    }

    void openEditorMenu() throws Exception {
        Edt.run(() -> {
            JRootPane root = new JRootPane();
            NotebookWindow.installEditor(root, appearance);
            book = EditorComponents.find(root, PageCanvas.class).getNotebook();
            JMenu view = root.getJMenuBar().getMenu(2);
            menu = (JMenu) view.getItem(view.getItemCount() - 1);
            assertEquals(I18n.text("settings.theme"), menu.getText());
        });
    }

    void observeSystemTheme() throws Exception {
        Edt.run(() -> {
            menu = appearance.themeMenu();
            UIManager.addPropertyChangeListener(listener);
        });
    }

    void select(ThemeMode mode) throws Exception {
        Edt.run(() -> menu.getItem(mode.ordinal()).doClick(0));
    }

    void assertState(String state) throws Exception {
        ThemeState actual = Edt.call(() -> new ThemeState(IntStream.range(0, menu.getItemCount())
                .mapToObj(index -> menu.getItem(index).isSelected())
                .toList(), profile.getPreferences().get("theme", "")));
        assertEquals(expected.get(state), actual, state);
    }

    void assertDarkPaper(boolean dark) throws Exception {
        assertEquals(dark, Edt.call(() -> UIManager.getColor("Notes.darkPaper") != null));
    }

    void assertRestartSelects(ThemeMode mode) throws Exception {
        Edt.run(() -> {
            Appearance restarted = new Appearance(profile, () -> true);
            try {
                assertTrue(restarted.themeMenu().getItem(mode.ordinal()).isSelected());
            } finally {
                restarted.close();
            }
        });
    }

    void awaitDesktopTheme() throws InterruptedException {
        assertTrue(detected.await(3, TimeUnit.SECONDS), "desktop detection outside the EDT");
        assertTrue(applied.await(3, TimeUnit.SECONDS), "desktop theme applied to Swing");
    }

    @Override
    public void close() throws Exception {
        appearance.close();
        Edt.run(() -> {
            if (book != null) {
                book.close();
            }
            UIManager.removePropertyChangeListener(listener);
            UIManager.setLookAndFeel(previous);
        });
    }
}
