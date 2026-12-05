package org.dustyroom.notes.support.tiff;

import java.util.List;
import java.util.stream.IntStream;
import lombok.Value;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;

@Value
class PaperLayout {
    Paper defaultPaper;
    List<Paper> pages;

    static PaperLayout read(Notebook book) {
        List<Paper> paper = IntStream.range(0, book.pageCount())
                                     .mapToObj(book::paper)
                                     .toList();
        return new PaperLayout(book.getDefaultPaper(), paper);
    }
}
