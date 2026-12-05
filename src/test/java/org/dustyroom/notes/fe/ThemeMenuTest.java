package org.dustyroom.notes.fe;

import java.beans.PropertyChangeListener;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;
import javax.swing.JMenu;
import javax.swing.JRootPane;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import org.dustyroom.notes.be.i18n.I18n;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ThemeMenuTest extends EditorTestBase {
    @Test
    void menuAppliesFixedThemesAndRestoresTheSavedMode() throws Exception {
        Preferences preferences = getProfile().getPreferences();
        LookAndFeel original = UIManager.getLookAndFeel();
        Appearance appearance = new Appearance(getProfile(), () -> false);
        try {
            SwingUtilities.invokeAndWait(() -> {
                JRootPane root = new JRootPane();
                NotebookWindow.installEditor(root, appearance);
                JMenu view = root.getJMenuBar().getMenu(2);
                JMenu themes = (JMenu) view.getItem(view.getItemCount() - 1);
                assertEquals(I18n.text("settings.theme"), themes.getText());
                assertEquals(3, themes.getItemCount());
                assertTrue(themes.getItem(0).isSelected());
                themes.getItem(2).doClick(0);
                assertTrue(themes.getItem(2).isSelected());
                assertFalse(themes.getItem(0).isSelected());
                assertNotNull(UIManager.getColor("Notes.darkPaper"));
                assertEquals("Dark", preferences.get("theme", ""));
                themes.getItem(1).doClick(0);
                assertNull(UIManager.getColor("Notes.darkPaper"));
                assertEquals("Light", preferences.get("theme", ""));

                Appearance restarted = new Appearance(getProfile(), () -> true);
                try {
                    assertTrue(restarted.themeMenu().getItem(1).isSelected());
                } finally {
                    restarted.close();
                }
            });
        } finally {
            appearance.close();
            SwingUtilities.invokeAndWait(() -> assertDoesNotThrow(() -> UIManager.setLookAndFeel(original)));
        }
    }

    @Test
    void systemSelectionQueriesDesktopImmediatelyOutsideTheEventThread() throws Exception {
        Preferences preferences = getProfile().getPreferences();
        preferences.put("theme", "Light");
        CountDownLatch detected = new CountDownLatch(1);
        CountDownLatch applied = new CountDownLatch(1);
        LookAndFeel original = UIManager.getLookAndFeel();
        Appearance appearance = new Appearance(getProfile(), () -> {
            if (!SwingUtilities.isEventDispatchThread()) {
                detected.countDown();
            }
            return true;
        });
        PropertyChangeListener listener = event -> {
            if ("lookAndFeel".equals(event.getPropertyName()) && UIManager.getColor("Notes.darkPaper") != null) {
                applied.countDown();
            }
        };
        try {
            SwingUtilities.invokeAndWait(() -> {
                UIManager.addPropertyChangeListener(listener);
                JMenu themes = appearance.themeMenu();
                themes.getItem(0).doClick(0);
                assertTrue(themes.getItem(0).isSelected());
                assertEquals("System", preferences.get("theme", ""));
            });
            assertTrue(detected.await(3, TimeUnit.SECONDS));
            assertTrue(applied.await(3, TimeUnit.SECONDS));
        } finally {
            appearance.close();
            SwingUtilities.invokeAndWait(() -> {
                UIManager.removePropertyChangeListener(listener);
                assertDoesNotThrow(() -> UIManager.setLookAndFeel(original));
            });
        }
    }
}
