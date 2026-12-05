package org.dustyroom.notes.support.editor;

import java.util.List;
import java.util.Map;
import lombok.Value;
import org.dustyroom.notes.support.ink.InkPixels;

@Value
public class CanvasCase {
    String surface;
    int width;
    int height;
    int viewWidth;
    int viewHeight;
    Map<String, List<PointerSample>> gestures;
    Map<String, InkPixels> pixels;
}
