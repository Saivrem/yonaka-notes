package org.dustyroom.notes.support.home;

import lombok.Value;
import org.dustyroom.notes.be.models.NotebookPaper;

@Value
class CopyState {
    boolean originalExists;
    boolean copyExists;
    int savedPage;
    NotebookPaper paper;
    boolean importPresent;
}
