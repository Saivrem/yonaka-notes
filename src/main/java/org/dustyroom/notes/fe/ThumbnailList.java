package org.dustyroom.notes.fe;

import lombok.RequiredArgsConstructor;
import lombok.AccessLevel;

import java.awt.*;
import java.awt.event.MouseEvent;
import javax.swing.*;
import org.dustyroom.notes.be.i18n.I18n;

@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class ThumbnailList extends JList<Integer> {
    private final NotebookFiles files;
    private int pressed = -1;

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
            int index = trashAt(event.getPoint());
            if (event.getID() == MouseEvent.MOUSE_PRESSED) {
                pressed = index;
            }
            if (event.getID() == MouseEvent.MOUSE_RELEASED && pressed >= 0) {
                int target = pressed;
                pressed = -1;
                if (isEnabled() && target == index) {
                    files.deletePage(target);
                }
                return;
            }
            if (index >= 0) {
                return;
            }
        }
        super.processMouseEvent(event);
    }

    @Override
    protected void processMouseMotionEvent(MouseEvent event) {
        if (pressed < 0) {
            super.processMouseMotionEvent(event);
        }
    }
}
