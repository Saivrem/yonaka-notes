package org.dustyroom.notes.fe;

import org.dustyroom.notes.fe.i18n.UiText;
import java.awt.*;
import javax.swing.JSlider;
import javax.swing.plaf.basic.BasicSliderUI;

final class WidthSlider extends JSlider {
    private final PageCanvas page;

    WidthSlider(PageCanvas page) {
        super(1, 8, PageCanvas.DEFAULT_WIDTH);
        this.page = page;
        setPreferredSize(new Dimension(132, EditorButton.TOOL_HEIGHT));
        UiText.tooltip(this, "ink.width");
        UiText.accessible(this, "ink.width");
        addChangeListener(event -> page.setPenWidth(getValue()));
    }

    @Override
    public void updateUI() {
        super.updateUI();
        setUI(new ThumbUI());
    }

    private final class ThumbUI extends BasicSliderUI {
        ThumbUI() {
            super(WidthSlider.this);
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
                int diameter = (int) Math.round(page.previewWidth());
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
}
