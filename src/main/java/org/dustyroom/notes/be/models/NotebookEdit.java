package org.dustyroom.notes.be.models;

import lombok.Value;

@Value
class NotebookEdit {
    NotebookSheet sheet;
    InkEdit ink;
    PaperEdit paper;
    int removedIndex;

    boolean isDeletion() {
        return removedIndex >= 0;
    }
}
