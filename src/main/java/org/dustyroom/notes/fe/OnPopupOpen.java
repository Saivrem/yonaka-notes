package org.dustyroom.notes.fe;

import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
final class OnPopupOpen implements PopupMenuListener {
    private final Runnable opened;

    @Override
    public void popupMenuWillBecomeVisible(PopupMenuEvent event) {
        opened.run();
    }

    @Override
    public void popupMenuWillBecomeInvisible(PopupMenuEvent event) {}

    @Override
    public void popupMenuCanceled(PopupMenuEvent event) {}
}
