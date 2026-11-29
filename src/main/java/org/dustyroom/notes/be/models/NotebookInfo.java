package org.dustyroom.notes.be.models;

import java.util.UUID;

public record NotebookInfo(UUID id, String title, String description) {
    public NotebookInfo withId(UUID value) {
        return new NotebookInfo(value, title, description);
    }
}
