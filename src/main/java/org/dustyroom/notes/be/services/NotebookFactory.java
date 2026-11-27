package org.dustyroom.notes.be.services;

import java.awt.Color;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.utils.RasterImages;

public final class NotebookFactory {
    private NotebookFactory() {
    }

    public static Notebook createBlank() {
        return new Notebook(RasterImages.filled(480, 640, Color.WHITE));
    }
}
