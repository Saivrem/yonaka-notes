package org.dustyroom.notes.be.services;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.models.Notebook;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class NotebookFactory {
    public static Notebook createBlank() {
        return Notebook.blank(480, 640);
    }
}
