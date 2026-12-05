package org.dustyroom.notes.fe;

import java.awt.Point;
import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JRootPane;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.fe.i18n.UiText;

import static org.dustyroom.notes.fe.InkColorControlsTest.button;
import static org.junit.jupiter.api.Assertions.*;

final class TranslatedNotebook {
    record Labels(String file, String newNotebook, String page, String help, String about, String undo,
                  String eraser, String clear, String brush) {}

    private final JRootPane root;
    private final PageCanvas canvas;
    private final Notebook notebook;
    private final AbstractButton clear;
    private final AbstractButton brush;
    private final AbstractButton eraser;
    private final Point point = new Point(10, 10);
    private final int ink;

    TranslatedNotebook(JRootPane root, Labels english) {
        this.root = root;
        canvas = EditorComponents.find(root, PageCanvas.class);
        notebook = canvas.notebook();
        notebook.draw(point, point, 4);
        ink = pixel();
        clear = button(root, english.clear());
        brush = button(root, english.brush());
        eraser = button(root, english.eraser());
        assertLabels(english);
        brush.doClick(0);
    }

    void switchTo(String id, Labels expected) {
        I18n.select(id);
        UiText.refresh();
        assertLabels(expected);
        assertSame(notebook, canvas.notebook());
        assertTrue(notebook.isModified());
        assertEquals(ink, pixel());
    }

    void clearAndUndo() {
        clear.doClick(0);
        assertEquals(0, pixel());
        canvas.undo.actionPerformed(null);
        assertEquals(ink, pixel());
    }

    private void assertLabels(Labels expected) {
        JMenuBar menu = root.getJMenuBar();
        JMenu file = menu.getMenu(0);
        JMenu help = menu.getMenu(menu.getMenuCount() - 1);
        Labels actual = new Labels(file.getText(), file.getItem(0).getText(), menu.getMenu(3).getText(),
                help.getText(), help.getItem(0).getText(), (String) canvas.undo.getValue(Action.NAME),
                eraser.getAccessibleContext().getAccessibleName(), clear.getToolTipText(), brush.getToolTipText());
        assertEquals(expected, actual);
        assertSame(brush, button(root, expected.brush()));
        assertSame(clear, button(root, expected.clear()));
        assertSame(eraser, button(root, expected.eraser()));
    }

    private int pixel() {
        return notebook.page().getRGB(point.x, point.y);
    }
}
