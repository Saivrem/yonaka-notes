package org.dustyroom.notes.fe;

import java.awt.event.HierarchyBoundsListener;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.Timer;

final class HomeCardHover extends MouseAdapter implements HierarchyBoundsListener {
    private final JButton button;
    private final JLabel cover;
    private final HomeCardDescription note;
    private final Timer delay;

    private HomeCardHover(JButton button, JLabel cover, String summary) {
        this.button = button;
        this.cover = cover;
        note = new HomeCardDescription(summary);
        delay = new Timer(1000, event -> showDescription());
        delay.setRepeats(false);
    }

    static void install(JButton button, JLabel cover, String summary) {
        HomeCardHover hover = new HomeCardHover(button, cover, summary);
        button.getAccessibleContext().setAccessibleDescription(summary);
        cover.setLayout(null);
        cover.add(hover.note);
        button.addMouseListener(hover);
        button.addMouseMotionListener(hover);
        button.addHierarchyBoundsListener(hover);
        button.addPropertyChangeListener("enabled", event -> hover.dismiss());
        button.addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && !button.isShowing()) {
                hover.dismiss();
            }
        });
    }

    private void showDescription() {
        int width = cover.getWidth() - 8;
        if (width <= 0 || !button.isEnabled() || button.getModel().isPressed()) {
            return;
        }
        note.setSize(width, Short.MAX_VALUE);
        int height = Math.min(note.getPreferredSize().height, cover.getHeight() - 8);
        if (height > 0) {
            note.setBounds(4, cover.getHeight() - height - 4, width, height);
            note.setVisible(true);
        }
    }

    private void dismiss() {
        delay.stop();
        note.setVisible(false);
    }

    @Override
    public void mouseMoved(MouseEvent event) {
        dismiss();
        if (button.isEnabled()) {
            delay.restart();
        }
    }

    @Override
    public void mouseEntered(MouseEvent event) {
        mouseMoved(event);
    }

    @Override
    public void mouseExited(MouseEvent event) {
        dismiss();
    }

    @Override
    public void mousePressed(MouseEvent event) {
        dismiss();
    }

    @Override
    public void mouseDragged(MouseEvent event) {
        dismiss();
    }

    @Override
    public void ancestorMoved(HierarchyEvent event) {
        dismiss();
    }

    @Override
    public void ancestorResized(HierarchyEvent event) {
        dismiss();
    }
}
