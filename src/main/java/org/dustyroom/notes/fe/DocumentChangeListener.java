package org.dustyroom.notes.fe;

import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
final class DocumentChangeListener implements DocumentListener {
    private final Runnable changed;

    @Override
    public void insertUpdate(DocumentEvent event) {
        changed.run();
    }

    @Override
    public void removeUpdate(DocumentEvent event) {
        changed.run();
    }

    @Override
    public void changedUpdate(DocumentEvent event) {
        changed.run();
    }
}
