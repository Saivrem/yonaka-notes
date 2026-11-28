package org.dustyroom.notes.be.models;

import java.util.Map;

public record NotebookPaper(Paper defaultPaper, Map<Integer, Paper> overrides) {
    public NotebookPaper {
        overrides = Map.copyOf(overrides);
    }
}
