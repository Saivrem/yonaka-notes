package org.dustyroom.notes.fe;

import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.fe.i18n.UiText;
import org.dustyroom.notes.support.editor.Edt;
import org.dustyroom.notes.support.languages.ShippedCatalogs;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.junit.jupiter.api.Assertions.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class ShortcutSteps {
    static void assertBindings(FileSession editor, String catalog) throws Exception {
        String language = ShippedCatalogs.read(catalog).getId();
        List<String> keys = ROOT.jsonList("editor/files/accelerators.json", String.class);
        Edt.run(() -> {
            String original = I18n.language().getId();
            try {
                I18n.select(language);
                UiText.refresh();
                int mask = GraphicsEnvironment.isHeadless() ? InputEvent.CTRL_DOWN_MASK
                        : Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
                List<KeyStroke> expected = keys.stream()
                                               .map(KeyStroke::getKeyStroke)
                                               .map(key -> KeyStroke.getKeyStroke(key.getKeyCode(), key.getModifiers() | mask))
                                               .toList();
                List<KeyStroke> actual = new ArrayList<>();
                for (int index = 0; index < expected.size(); index++) {
                    actual.add(editor.files.getItem(index).getAccelerator());
                }
                assertEquals(expected, actual, language);
                Set<KeyStroke> used = new HashSet<>();
                for (int index = 0; index < editor.root.getJMenuBar().getMenuCount(); index++) {
                    assertUnique(editor.root.getJMenuBar().getMenu(index), used);
                }
            } finally {
                I18n.select(original);
                UiText.refresh();
            }
        });
    }

    private static void assertUnique(JMenu menu, Set<KeyStroke> used) {
        for (int i = 0; i < menu.getItemCount(); i++) {
            JMenuItem item = menu.getItem(i);
            if (item instanceof JMenu child) {
                assertUnique(child, used);
            } else if (item != null && item.getAccelerator() != null) {
                assertTrue(used.add(item.getAccelerator()), item.getText());
            }
        }
    }

    static void pressNew(FileSession editor) throws Exception {
        Edt.run(() -> {
            JMenuItem item = editor.files.getItem(0);
            KeyStroke key = item.getAccelerator();
            Object binding = item.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(key);
            Action action = item.getActionMap().get(binding);
            assertNotNull(action);
            KeyEvent press = new KeyEvent(item, KeyEvent.KEY_PRESSED, System.currentTimeMillis(),
                    key.getModifiers(), key.getKeyCode(), KeyEvent.CHAR_UNDEFINED);
            SwingUtilities.notifyAction(action, key, press, item, press.getModifiersEx());
        });
    }
}
