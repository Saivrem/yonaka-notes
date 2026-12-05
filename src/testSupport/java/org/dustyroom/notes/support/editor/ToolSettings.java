package org.dustyroom.notes.support.editor;

import lombok.Value;
import org.dustyroom.notes.be.models.DrawingTool;

@Value
public class ToolSettings {
    DrawingTool tool;
    int opacity;
    int maximumOpacity;
    String rgb;
}
