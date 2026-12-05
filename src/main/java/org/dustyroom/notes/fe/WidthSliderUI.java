package org.dustyroom.notes.fe;

import java.awt.*;
import javax.swing.plaf.basic.BasicSliderUI;

final class WidthSliderUI extends BasicSliderUI {
    private final WidthSlider widthSlider;

    WidthSliderUI(WidthSlider widthSlider) {
        super(widthSlider);
        this.widthSlider = widthSlider;
    }

    @Override
    protected Dimension getThumbSize() {
        return new Dimension(34, 34);
    }

    @Override
    public void paintThumb(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int x = thumbRect.x + thumbRect.width / 2;
            int y = thumbRect.y + thumbRect.height / 2;
            int diameter = (int) Math.round(widthSlider.getPreviewWidth());
            int knob = Math.max(16, diameter + 2);
            g.setColor(slider.getBackground());
            g.fillOval(x - knob / 2, y - knob / 2, knob, knob);
            g.setColor(slider.getForeground());
            g.drawOval(x - knob / 2, y - knob / 2, knob, knob);
            g.fillOval(x - diameter / 2, y - diameter / 2, diameter, diameter);
        } finally {
            g.dispose();
        }
    }
}
