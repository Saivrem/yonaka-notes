package org.dustyroom.notes.be.models;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Value;

@Value
@AllArgsConstructor(access = AccessLevel.PRIVATE)
class NotebookEdit {
    NotebookSheet sheet;
    InkEdit ink;
    PaperEdit paper;
    int removedIndex;
    PageMove move;

    NotebookEdit(NotebookSheet sheet, InkEdit ink) {
        this(sheet, ink, null, -1, null);
    }

    NotebookEdit(NotebookSheet sheet, PaperEdit paper) {
        this(sheet, null, paper, -1, null);
    }

    NotebookEdit(NotebookSheet sheet, int removedIndex) {
        this(sheet, null, null, removedIndex, null);
    }

    NotebookEdit(NotebookSheet sheet, PageMove move) {
        this(sheet, null, null, -1, move);
    }

    boolean isDeletion() {
        return removedIndex >= 0;
    }
}
