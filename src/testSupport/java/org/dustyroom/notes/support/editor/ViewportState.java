package org.dustyroom.notes.support.editor;

import lombok.Value;

@Value
public class ViewportState {
    boolean horizontal;
    boolean vertical;
    int width;
    int height;
}
