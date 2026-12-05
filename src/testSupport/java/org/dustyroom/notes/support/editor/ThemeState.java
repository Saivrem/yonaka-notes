package org.dustyroom.notes.support.editor;

import java.util.List;
import lombok.Value;

@Value
public class ThemeState {
    List<Boolean> selected;
    String stored;
}
