package org.dustyroom.notes.support.page;

import lombok.Value;
import org.dustyroom.notes.be.models.Notebook;

@Value
class HistoryState {
    int pages;
    int current;
    boolean modified;
    boolean undo;
    boolean redo;

    static HistoryState read(Notebook book) {
        return new HistoryState(book.pageCount(), book.currentIndex(), book.isModified(), book.canUndo(), book.canRedo());
    }
}
