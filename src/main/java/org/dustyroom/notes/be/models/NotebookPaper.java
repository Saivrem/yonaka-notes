package org.dustyroom.notes.be.models;

import java.util.Map;
import lombok.Value;

@Value
public class NotebookPaper {
    Paper defaultPaper;
    Map<Integer, Paper> overrides;

    public NotebookPaper(Paper defaultPaper, Map<Integer, Paper> overrides) {
        this.defaultPaper = defaultPaper;
        this.overrides = Map.copyOf(overrides);
    }
}
