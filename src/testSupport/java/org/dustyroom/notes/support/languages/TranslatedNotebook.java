package org.dustyroom.notes.support.languages;

import java.awt.Container;
import java.awt.Point;
import java.util.function.Supplier;
import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JRootPane;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.fe.i18n.UiText;

import static org.dustyroom.notes.support.editor.EditorComponents.button;
import static org.junit.jupiter.api.Assertions.*;

public final class TranslatedNotebook {
    private final JRootPane root;
    private final Container toolbar;
    private final Supplier<Notebook> currentNotebook;
    private final Action undo;
    private final Notebook notebook;
    private final AbstractButton clear;
    private final AbstractButton brush;
    private final AbstractButton eraser;
    private final Point point = new Point(10, 10);
    private final int ink;

    public TranslatedNotebook(JRootPane root, Container toolbar, Supplier<Notebook> currentNotebook, Action undo, Labels english) {
        this.root = root;
        this.toolbar = toolbar;
        this.currentNotebook = currentNotebook;
        this.undo = undo;
        notebook = currentNotebook.get();
        notebook.draw(point, point, 4);
        ink = pixel();
        clear = button(toolbar, english.getClear());
        brush = button(toolbar, english.getBrush());
        eraser = button(toolbar, english.getEraser());
        assertLabels(english);
        brush.doClick(0);
    }

    public void switchTo(String id, Labels expected) {
        I18n.select(id);
        UiText.refresh();
        assertLabels(expected);
        assertSame(notebook, currentNotebook.get());
        assertTrue(notebook.isModified());
        assertEquals(ink, pixel());
    }

    public void clearAndUndo() {
        clear.doClick(0);
        assertEquals(0, pixel());
        undo.actionPerformed(null);
        assertEquals(ink, pixel());
    }

    private void assertLabels(Labels expected) {
        JMenuBar menu = root.getJMenuBar();
        JMenu file = menu.getMenu(0);
        JMenu help = menu.getMenu(menu.getMenuCount() - 1);
        Labels actual = new Labels(file.getText(), file.getItem(0).getText(), menu.getMenu(3).getText(),
                help.getText(), help.getItem(0).getText(), help.getItem(1).getText(), (String) undo.getValue(Action.NAME),
                eraser.getAccessibleContext().getAccessibleName(), clear.getToolTipText(), brush.getToolTipText());
        assertEquals(expected, actual);
        assertSame(brush, button(toolbar, expected.getBrush()));
        assertSame(clear, button(toolbar, expected.getClear()));
        assertSame(eraser, button(toolbar, expected.getEraser()));
    }

    private int pixel() {
        return notebook.getPage().getRGB(point.x, point.y);
    }
}
