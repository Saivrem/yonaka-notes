package org.dustyroom.notes.be.models;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Value;

/** Zero-based positions of a sheet before and after a move within one notebook. */
@Value
@AllArgsConstructor(access = AccessLevel.PACKAGE)
public class PageMove {
    int from;
    int to;

    /** Returns the new position of the sheet previously at the given index. */
    public int newIndex(int index) {
        if (index == from) {
            return to;
        }
        if (from < index && index <= to) {
            return index - 1;
        }
        if (to <= index && index < from) {
            return index + 1;
        }
        return index;
    }

    PageMove reversed() {
        return new PageMove(to, from);
    }
}
