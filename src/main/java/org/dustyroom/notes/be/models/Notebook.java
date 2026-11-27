package org.dustyroom.notes.be.models;

import java.awt.image.BufferedImage;
import java.util.Objects;

public record Notebook(BufferedImage page) {
    public Notebook {
        Objects.requireNonNull(page, "page");
    }
}
