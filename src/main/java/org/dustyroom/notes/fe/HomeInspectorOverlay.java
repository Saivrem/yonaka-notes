package org.dustyroom.notes.fe;

import java.awt.AWTEvent;
import java.awt.Color;
import java.awt.Graphics;
import javax.swing.JPanel;

final class HomeInspectorOverlay extends JPanel {
    private final JPanel inspector;

    HomeInspectorOverlay(JPanel inspector) {
        super(null);
        this.inspector = inspector;
        setOpaque(false);
        // The overlay receives clicks outside the inspector while the library is covered.
        enableEvents(AWTEvent.MOUSE_EVENT_MASK);
        add(inspector);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        graphics.setColor(new Color(0, 0, 0, 105));
        graphics.fillRect(0, 0, getWidth(), getHeight());
    }

    @Override
    public void doLayout() {
        int width = Math.min(740, Math.max(1, getWidth() - 24));
        int height = Math.min(550, Math.max(1, getHeight() - 24));
        inspector.setBounds((getWidth() - width) / 2, (getHeight() - height) / 2, width, height);
    }
}
