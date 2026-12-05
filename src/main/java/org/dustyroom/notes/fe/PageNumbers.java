package org.dustyroom.notes.fe;

import javax.swing.AbstractListModel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
final class PageNumbers extends AbstractListModel<Integer> {
    @Getter
    private final int size;

    @Override
    public Integer getElementAt(int index) {
        return index + 1;
    }
}
