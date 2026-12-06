package org.dustyroom.notes.fe;

import java.awt.Point;
import java.awt.event.MouseWheelEvent;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

final class PageScrollPane extends JScrollPane {
    private final PageWorkspace workspace;

    PageScrollPane(PageWorkspace workspace) {
        super(workspace);
        this.workspace = workspace;
    }

    @Override
    protected void processMouseWheelEvent(MouseWheelEvent event) {
        if ((event.getModifiersEx() & NotebookWindow.menuShortcutMask()) != 0) {
            Point anchor = SwingUtilities.convertPoint(this, event.getPoint(), getViewport());
            if (getViewport().contains(anchor)) {
                workspace.stepZoom(-event.getPreciseWheelRotation(), anchor);
                event.consume();
                return;
            }
        }
        super.processMouseWheelEvent(event);
    }
}
