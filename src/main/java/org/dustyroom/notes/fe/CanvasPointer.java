package org.dustyroom.notes.fe;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.SwingUtilities;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
final class CanvasPointer extends MouseAdapter {
    private final PageCanvas page;

    @Override
    public void mouseMoved(MouseEvent event) {
        page.pointerAt(event.getPoint());
    }

    @Override
    public void mouseExited(MouseEvent event) {
        page.pointerAt(null);
    }

    @Override
    public void mousePressed(MouseEvent event) {
        if (!page.isNativeInput() && SwingUtilities.isLeftMouseButton(event)) {
            page.beginStroke(event.getPoint(), Double.NaN);
        }
    }

    @Override
    public void mouseDragged(MouseEvent event) {
        if (!page.isNativeInput() && (event.getModifiersEx() & MouseEvent.BUTTON1_DOWN_MASK) != 0) {
            page.continueStroke(event.getPoint(), Double.NaN);
        }
    }

    @Override
    public void mouseReleased(MouseEvent event) {
        if (!page.isNativeInput() && SwingUtilities.isLeftMouseButton(event)) {
            page.endStroke(event.getPoint());
        }
    }
}
