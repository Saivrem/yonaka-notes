package org.dustyroom.notes.fe;

import java.awt.*;
import java.awt.dnd.DragSource;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import javax.swing.*;
import org.dustyroom.notes.be.i18n.I18n;

final class ThumbnailList extends JList<Integer> {
    private static final KeyStroke ESCAPE = KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0);
    private static final int SCROLL_MARGIN = 20;
    private static final int LINE_HEIGHT = 4;
    private final NotebookFiles files;
    private final Timer scroll = new Timer(60, event -> scrollAtEdge());
    private Point pressed;
    private boolean trashPressed;
    private Point viewportPointer;
    private int insertion = -1;

    ThumbnailList(NotebookFiles files) {
        this.files = files;
        getActionMap().put("cancelPageDrag", new EditorAction(null, this::cancel));
        addPropertyChangeListener("enabled", event -> cancel());
        files.addPropertyChangeListener("pageMoved", event -> cancel());
    }

    static Rectangle trashBounds(Rectangle cell) {
        return new Rectangle(cell.x + cell.width - 27, cell.y + cell.height - 26, 24, 24);
    }

    private int trashAt(Point point) {
        int index = locationToIndex(point);
        if (index >= 0 && trashBounds(getCellBounds(index, index)).contains(point)) {
            return index;
        }
        return -1;
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        int index = trashAt(event.getPoint());
        return index < 0 ? null : I18n.text("page.deleteNumber", index + 1);
    }

    @Override
    protected void processMouseEvent(MouseEvent event) {
        if (SwingUtilities.isLeftMouseButton(event)) {
            if (event.getID() == MouseEvent.MOUSE_PRESSED) {
                // Selecting a sheet starts a load and disables this list. Wait for a click or a drop.
                cancel();
                if (isEnabled() && contains(event.getPoint())) {
                    requestFocusInWindow();
                    pressed = event.getPoint();
                    trashPressed = trashAt(pressed) >= 0;
                    getInputMap().put(ESCAPE, "cancelPageDrag");
                }
                return;
            }
            if (event.getID() == MouseEvent.MOUSE_RELEASED) {
                if (pressed != null) {
                    release(event.getPoint());
                }
                return;
            }
        }
        super.processMouseEvent(event);
    }

    @Override
    protected void processMouseMotionEvent(MouseEvent event) {
        if (event.getID() != MouseEvent.MOUSE_DRAGGED) {
            super.processMouseMotionEvent(event);
            return;
        }
        if (pressed == null || trashPressed || getModel().getSize() < 2) {
            return;
        }
        Point point = event.getPoint();
        if (viewportPointer == null && pressed.distance(point) < DragSource.getDragThreshold()) {
            return;
        }
        Rectangle view = getVisibleRect();
        viewportPointer = new Point(point.x - view.x, point.y - view.y);
        viewportChanged();
    }

    private void release(Point point) {
        int source = locationToIndex(pressed);
        boolean trash = trashPressed;
        boolean moving = viewportPointer != null;
        cancel();

        if (trash) {
            if (source == trashAt(point)) {
                files.deletePage(source);
            }
        } else if (moving) {
            int gap = gapAt(point);
            int target = gap > source ? gap - 1 : gap;
            if (target >= 0 && target != source) {
                files.movePage(source, target);
            }
        } else if (contains(point) && locationToIndex(point) == source && trashAt(point) < 0) {
            setSelectedIndex(source);
        }
    }

    private int gapAt(Point point) {
        if (!getVisibleRect().contains(point)) {
            return -1;
        }
        int index = locationToIndex(point);
        Rectangle cell = getCellBounds(index, index);
        return point.y < cell.getCenterY() ? index : index + 1;
    }

    void viewportChanged() {
        if (viewportPointer == null) {
            return;
        }
        // The viewport can scroll under a stationary pointer, including via the wheel.
        Rectangle view = getVisibleRect();
        int gap = gapAt(new Point(view.x + viewportPointer.x, view.y + viewportPointer.y));
        if (insertion != gap) {
            insertion = gap;
            repaint();
        }
        if (gap >= 0 && (viewportPointer.y < SCROLL_MARGIN || viewportPointer.y >= view.height - SCROLL_MARGIN)) {
            scroll.start();
        } else {
            scroll.stop();
        }
    }

    private void scrollAtEdge() {
        Rectangle view = getVisibleRect();
        if (viewportPointer == null) {
            scroll.stop();
            return;
        }
        int top = view.y;
        if (viewportPointer.y < SCROLL_MARGIN && top > 0) {
            view.y = Math.max(0, top - 16);
        } else if (viewportPointer.y >= view.height - SCROLL_MARGIN && top + view.height < getHeight()) {
            view.y = Math.min(getHeight() - view.height, top + 16);
        } else {
            scroll.stop();
            return;
        }
        scrollRectToVisible(view);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (insertion >= 0) {
            Rectangle view = getVisibleRect();
            int y = getInsets().top + insertion * getFixedCellHeight() - LINE_HEIGHT / 2;
            int bottom = view.y + Math.max(0, view.height - LINE_HEIGHT);
            graphics.setColor(UIManager.getColor("List.selectionBackground"));
            graphics.fillRect(0, Math.clamp(y, view.y, bottom), getWidth(), LINE_HEIGHT);
        }
    }

    @Override
    protected void processFocusEvent(FocusEvent event) {
        if (event.getID() == FocusEvent.FOCUS_LOST) {
            cancel();
        }
        super.processFocusEvent(event);
    }

    @Override
    public void removeNotify() {
        cancel();
        super.removeNotify();
    }

    private void cancel() {
        if (pressed == null) {
            return;
        }
        scroll.stop();
        getInputMap().remove(ESCAPE);
        pressed = null;
        trashPressed = false;
        viewportPointer = null;
        insertion = -1;
        repaint();
    }
}
