package org.dustyroom.notes.be.models;

import java.util.UUID;

public record NotebookInfo(UUID id, String title, String description, NotebookCover cover) {
    public NotebookInfo(UUID id, String title, String description) {
        this(id, title, description, NotebookCover.PAGE);
    }

    public NotebookInfo withId(UUID value) {
        return new NotebookInfo(value, title, description, cover);
    }
}
