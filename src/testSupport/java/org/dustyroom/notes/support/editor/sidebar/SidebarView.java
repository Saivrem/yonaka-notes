package org.dustyroom.notes.support.editor.sidebar;

import java.util.List;
import lombok.Value;

@Value
public class SidebarView {
    int page;
    int count;
    Boolean modified;
    List<Boolean> canvas;
    List<List<Boolean>> previews;
}
