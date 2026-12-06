package org.dustyroom.notes.fe;

import java.awt.Dimension;
import java.awt.event.MouseWheelEvent;
import java.awt.Point;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.editor.ViewportState;

import static org.junit.jupiter.api.Assertions.*;

final class ViewportFixture {
    private final PageCanvas canvas;
    private final PageWorkspace workspace;
    private final JScrollPane scroll;
    private final JTextField percent;

    ViewportFixture(PageCanvas canvas) {
        this.canvas = canvas;
        workspace = new PageWorkspace(canvas);
        scroll = new PageScrollPane(workspace);
        percent = EditorComponents.find(new ZoomControl(workspace), JTextField.class);
    }

    void fitWindow(int width, int height) {
        workspace.setZoom(ZoomMode.FIT_WINDOW, 100);
        resize(width, height);
        assertTrue(canvas.getX() > canvas.getY());
        assertFalse(scroll.getHorizontalScrollBar().isVisible());
        assertFalse(scroll.getVerticalScrollBar().isVisible());
        assertEquals(0.75, (double) canvas.getWidth() / canvas.getHeight(), 0.01);
    }

    void resize(int width, int height) {
        scroll.setSize(width, height);
        scroll.doLayout();
        scroll.getViewport().doLayout();
        workspace.doLayout();
    }

    void wheelFromFitHeight(int width, int height) {
        workspace.setZoom(ZoomMode.FIT_HEIGHT, 100);
        resize(width, height);
        assertFalse(scroll.getVerticalScrollBar().isVisible());
        assertTrue(scroll.getHorizontalScrollBar().isVisible());
        double beforeScale = workspace.displayScale();
        Point anchor = new Point(width / 3, height / 3);
        Point before = SwingUtilities.convertPoint(scroll, anchor, canvas);
        wheel(anchor, NotebookWindow.menuShortcutMask(), -1);
        assertEquals(ZoomMode.MANUAL, workspace.getMode());
        assertEquals(Math.round(beforeScale * 120), workspace.getPercent());
        double ratio = workspace.displayScale() / beforeScale;
        Point after = SwingUtilities.convertPoint(scroll, anchor, canvas);
        assertEquals(before.x * ratio, after.x, 1.0);
        assertEquals(before.y * ratio, after.y, 1.0);
        int zoom = workspace.getPercent();
        int position = scroll.getViewport().getViewPosition().y;
        wheel(anchor, 0, 1);
        assertEquals(zoom, workspace.getPercent());
        assertTrue(scroll.getViewport().getViewPosition().y > position);
    }

    private void wheel(Point anchor, int modifiers, int rotation) {
        scroll.dispatchEvent(new MouseWheelEvent(scroll, MouseWheelEvent.MOUSE_WHEEL, 0, modifiers,
                anchor.x, anchor.y, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, rotation));
    }

    void enterZoom(String text) {
        percent.setText(text);
        percent.postActionEvent();
    }

    void assertManualZoom(String expected) {
        assertEquals(ZoomMode.MANUAL, workspace.getMode());
        assertEquals(expected, percent.getText());
    }

    ViewportState state() {
        return new ViewportState(scroll.getHorizontalScrollBar().isVisible(), scroll.getVerticalScrollBar().isVisible(),
                canvas.getWidth(), canvas.getHeight());
    }

    void panAndDraw(Point position, Point pointer) {
        scroll.getViewport().setViewPosition(position);
        assertFalse(canvas.getNotebook().isModified());
        Point mark = SwingUtilities.convertPoint(scroll.getViewport(), pointer, canvas);
        canvas.setPenWidth(5);
        canvas.beginStroke(mark, 1);
        canvas.endStroke(mark);
    }

    void markCenterAfterResize(int width, int height) {
        resize(width, height);
        assertEquals(scroll.getViewport().getWidth(), canvas.getWidth() + 2 * canvas.getX());
        assertEquals(Math.round(canvas.getWidth() * 160.0 / 120), canvas.getHeight());
        assertTrue(scroll.getVerticalScrollBar().isVisible());
        assertFalse(scroll.getHorizontalScrollBar().isVisible());
        scroll.getViewport().setViewPosition(new Point(0, 20));
        Point mark = SwingUtilities.convertPoint(scroll.getViewport(), canvas.getX() + canvas.getWidth() / 2,
                canvas.getY() + (int) Math.ceil(80 * canvas.scale()) - 20, canvas);
        canvas.beginStroke(mark, 1);
        canvas.endStroke(mark);
    }

    void assertCenteredOverRaster(int width, int height) {
        assertTrue(canvas.getX() > 0 && canvas.getY() > 0);
        Notebook notebook = canvas.getNotebook();
        assertEquals(new Dimension(width, height), new Dimension(notebook.getPage().getWidth(), notebook.getPage().getHeight()));
    }
}
