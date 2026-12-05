package org.dustyroom.notes.fe;

import org.dustyroom.notes.fe.i18n.UiText;
import java.awt.*;
import javax.swing.JSlider;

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

    double getPreviewWidth() {
        return page.previewWidth();
    }

    @Override
    public void updateUI() {
        super.updateUI();
        setUI(new WidthSliderUI(this));
    }
}
