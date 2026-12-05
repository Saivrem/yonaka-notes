package org.dustyroom.notes.fe;

import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
final class HomeCardFocus extends FocusAdapter {
    private final HomeCards cards;
    private final JButton button;
    private final boolean paintBorder;

    @Override
    public void focusGained(FocusEvent event) {
        if (paintBorder) {
            button.setBorderPainted(true);
        }
        cards.scrollRectToVisible(SwingUtilities.convertRectangle(button.getParent(), button.getBounds(), cards));
    }

    @Override
    public void focusLost(FocusEvent event) {
        if (paintBorder) {
            button.setBorderPainted(false);
        }
    }
}
