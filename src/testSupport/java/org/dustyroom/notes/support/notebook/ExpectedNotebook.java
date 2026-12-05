package org.dustyroom.notes.support.notebook;

import java.util.List;
import lombok.Value;

@Value
class ExpectedNotebook {
    String metadata;
    List<String> pages;
}
