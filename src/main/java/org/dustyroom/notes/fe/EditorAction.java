package org.dustyroom.notes.fe;

import java.awt.event.ActionEvent;
import javax.swing.AbstractAction;

final class EditorAction extends AbstractAction {
    private final Runnable operation;

    EditorAction(String name, Runnable operation) {
        super(name);
        this.operation = operation;
    }

    @Override
    public void actionPerformed(ActionEvent event) {
        if (isEnabled()) {
            operation.run();
        }
    }
}
