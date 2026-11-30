package org.dustyroom.notes.be.models;

import java.awt.Color;

public enum DrawingTool {
    PEN(Color.BLACK, 100, 100),
    PENCIL(new Color(64, 64, 64), 100, 100),
    BRUSH(Color.BLACK, 100, 100),
    HIGHLIGHTER(Color.YELLOW, 25, 50),
    ERASER(Color.BLACK, 100, 100);

    public final Color defaultColor;
    public final int defaultOpacity;
    public final int maximumOpacity;

    DrawingTool(Color color, int opacity, int maximumOpacity) {
        defaultColor = color;
        defaultOpacity = opacity;
        this.maximumOpacity = maximumOpacity;
    }
}
