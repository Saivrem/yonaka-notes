package org.dustyroom.notes.be.models;

import java.awt.Point;
import java.awt.image.BufferedImage;
import java.util.Objects;
import org.dustyroom.notes.be.services.InkPen;

public final class Notebook {
    private final BufferedImage page;
    private boolean modified;

    public Notebook(BufferedImage page) {
        this.page = Objects.requireNonNull(page, "page");
    }

    public BufferedImage page() {
        return page;
    }

    public boolean isModified() {
        return modified;
    }

    public void draw(Point start, Point end, int width) {
        InkPen.draw(page, start, end, width);
        modified = true;
    }

    public void markSaved() {
        modified = false;
    }
}
