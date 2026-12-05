package org.dustyroom.notes.fe;

import java.awt.Point;
import javax.swing.*;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.fe.i18n.UiText;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LanguageSwitchTest extends EditorTestBase {
    @Test
    void switchesOpenNotebookLabelsWhileKeepingUnsavedInk() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            installEditor(root);
            PageCanvas canvas = EditorComponents.find(root, PageCanvas.class);
            Notebook notebook = canvas.notebook();
            Point point = new Point(10, 10);
            notebook.draw(point, point, 4);
            int ink = notebook.page().getRGB(10, 10);
            PenToolbar toolbar = EditorComponents.find(root, PenToolbar.class);
            AbstractButton clear = InkColorControlsTest.button(toolbar, "Clear page ink");
            assertEquals("Clear page ink", clear.getToolTipText());
            AbstractButton brush = InkColorControlsTest.button(root, "Ink brush");
            brush.doClick(0);
            try {
                I18n.select("ru-RU");
                UiText.refresh();
                assertSame(brush, InkColorControlsTest.button(root, "Кисть для туши"));
                assertEquals("Кисть для туши", brush.getToolTipText());
                JMenu help = root.getJMenuBar().getMenu(root.getJMenuBar().getMenuCount() - 1);
                assertEquals("Справка", help.getText());
                assertEquals("О Yonaka Notes", help.getItem(0).getText());
                assertEquals("Файл", root.getJMenuBar().getMenu(0).getText());
                assertEquals("Новая тетрадь", root.getJMenuBar().getMenu(0).getItem(0).getText());
                assertEquals("Отменить", canvas.undo.getValue(Action.NAME));
                assertNotNull(InkColorControlsTest.button(root, "Ластик"));
                assertEquals("Очистить чернила страницы", clear.getToolTipText());
                assertSame(clear, InkColorControlsTest.button(toolbar, "Очистить чернила страницы"));
                I18n.select("ja-JP");
                UiText.refresh();
                assertSame(brush, InkColorControlsTest.button(root, "墨筆"));
                assertEquals("墨筆", brush.getToolTipText());
                assertEquals("ページ", root.getJMenuBar().getMenu(3).getText());
                assertSame(notebook, canvas.notebook());
                assertEquals(ink, notebook.page().getRGB(10, 10));
                assertTrue(notebook.isModified());
                assertEquals("ページのインクを消去", clear.getToolTipText());
                assertSame(clear, InkColorControlsTest.button(toolbar, "ページのインクを消去"));
                clear.doClick(0);
                assertEquals(0, notebook.page().getRGB(10, 10));
                canvas.undo.actionPerformed(null);
                assertEquals(ink, notebook.page().getRGB(10, 10));
            } finally {
                I18n.select("en-US");
                UiText.refresh();
            }
        });
    }
}
