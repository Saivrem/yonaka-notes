package org.dustyroom.notes.be.services;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import org.dustyroom.notes.be.io.TiffWriter;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.io.TiffLayers;
import java.util.List;

public final class NotebookDocuments {
    private NotebookDocuments() {
    }

    public static void save(Notebook notebook, Path target, boolean saveAs) throws IOException {
        UUID id = saveAs ? UUID.randomUUID() : notebook.id();
        List<TiffLayers.Page> pages = TiffWriter.save(notebook, target, id);
        notebook.savedTo(target, pages);
        notebook.setId(id);
    }
}
