package org.dustyroom.notes.be.services;

import org.dustyroom.notes.be.models.Notebook;

public final class NotebookFactory {
    private NotebookFactory() {
    }

    public static Notebook createBlank() {
        return Notebook.blank(480, 640);
    }
}
