package org.dustyroom.notes.be.services;

import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.utils.RasterImages;

public final class NotebookFactory {
    private NotebookFactory() {
    }

    public static Notebook createBlank() {
        return new Notebook(RasterImages.blank(480, 640));
    }
}
