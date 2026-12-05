package org.dustyroom.notes.support.editor.controls;

import java.util.List;
import lombok.Value;

@Value
public class MenuGroup {
    String title;
    List<String> items;
}
