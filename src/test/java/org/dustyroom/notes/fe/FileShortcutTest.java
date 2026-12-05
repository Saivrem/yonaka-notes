package org.dustyroom.notes.fe;

import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.fe.i18n.UiText;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

import static org.junit.jupiter.api.Assertions.*;

@Isolated("Changes the application language while checking editor controls")
class FileShortcutTest extends EditorTestBase {
    @Test
    void fileAcceleratorsStayDistinctAcrossLanguages() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            installEditor(root);
            JMenu file = root.getJMenuBar().getMenu(0);
            int mask = GraphicsEnvironment.isHeadless() ? InputEvent.CTRL_DOWN_MASK
                    : Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
            List<KeyStroke> expected = List.of(KeyStroke.getKeyStroke(KeyEvent.VK_N, mask),
                    KeyStroke.getKeyStroke(KeyEvent.VK_O, mask), KeyStroke.getKeyStroke(KeyEvent.VK_S, mask),
                    KeyStroke.getKeyStroke(KeyEvent.VK_S, mask | InputEvent.SHIFT_DOWN_MASK));
            String original = I18n.language().getId();
            try {
                for (String language : List.of("en-US", "ru-RU", "ja-JP")) {
                    I18n.select(language);
                    UiText.refresh();
                    for (int i = 0; i < expected.size(); i++) {
                        assertEquals(expected.get(i), file.getItem(i).getAccelerator());
                    }
                    Set<KeyStroke> used = new HashSet<>();
                    for (int i = 0; i < root.getJMenuBar().getMenuCount(); i++) {
                        checkUnique(root.getJMenuBar().getMenu(i), used);
                    }
                }
            } finally {
                I18n.select(original);
                UiText.refresh();
            }
        });
    }

    private static void checkUnique(JMenu menu, Set<KeyStroke> used) {
        for (int i = 0; i < menu.getItemCount(); i++) {
            JMenuItem item = menu.getItem(i);
            if (item instanceof JMenu child) {
                checkUnique(child, used);
            } else if (item != null && item.getAccelerator() != null) {
                assertTrue(used.add(item.getAccelerator()), item.getText());
            }
        }
    }

    @Test
    void newShortcutHonorsCancellationAndBusyState() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            AtomicInteger prompts = new AtomicInteger();
            NotebookFiles files = installEditor(root, () -> null, () -> null, message -> fail(message),
                    () -> {
                        prompts.incrementAndGet();
                        return SaveDecision.CANCEL;
                    }, () -> fail("Unexpected quit"));
            PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
            Notebook original = canvas.getNotebook();
            Point point = new Point(10, 10);
            original.draw(point, point, 4);
            JMenuItem item = files.getItem(0);
            KeyStroke key = item.getAccelerator();
            Object binding = item.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(key);
            Action action = item.getActionMap().get(binding);
            assertNotNull(action);
            KeyEvent press = new KeyEvent(item, KeyEvent.KEY_PRESSED, System.currentTimeMillis(),
                    key.getModifiers(), key.getKeyCode(), KeyEvent.CHAR_UNDEFINED);
            SwingUtilities.notifyAction(action, key, press, item, press.getModifiersEx());
            assertEquals(1, prompts.get());
            assertSame(original, canvas.getNotebook());
            assertTrue(original.isModified());

            files.setEnabled(false);
            SwingUtilities.notifyAction(action, key, press, item, press.getModifiersEx());
            assertEquals(1, prompts.get());
            assertSame(original, canvas.getNotebook());
        });
    }
}
