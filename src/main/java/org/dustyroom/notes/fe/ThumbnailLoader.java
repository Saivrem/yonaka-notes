package org.dustyroom.notes.fe;

import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.swing.SwingWorker;
import lombok.Getter;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.StoredPage;
import org.dustyroom.notes.be.utils.RasterImages;

final class ThumbnailLoader extends SwingWorker<PageThumbnail, Void> implements AutoCloseable {
    private final PageSidebar sidebar;
    private final StoredPage source;
    private final StoredPage background;
    private final BufferedImage ink;
    private final BufferedImage paperImage;
    private final Paper paper;
    private final int density;
    private boolean closed;
    @Getter
    private final int index;
    @Getter
    private final int generation;

    ThumbnailLoader(PageSidebar sidebar, Notebook notebook, int index, int generation) {
        this.sidebar = sidebar;
        this.index = index;
        this.generation = generation;
        // The EDT owns the active ink. A stroke can start before the worker has even read its first row.
        BufferedImage cached = notebook.cachedPage(index);
        ink = cached == null ? null : RasterImages.copy(cached);
        BufferedImage cachedPaper = notebook.cachedBackground(index);
        // Paper edits replace the fitted raster. They never paint into it.
        paperImage = cachedPaper == cached ? ink : cachedPaper;
        source = ink == null ? notebook.storedPage(index) : null;
        paper = notebook.paper(index);
        background = paperImage == null && paper == Paper.IMAGE ? notebook.storedBackground(index) : null;
        if (source != null) {
            source.retain();
        }
        if (background != null) {
            background.retain();
        }
        density = notebook.density(index);
    }

    @Override
    protected synchronized PageThumbnail doInBackground() throws IOException {
        if (closed) {
            return null;
        }
        try {
            BufferedImage renderedPaper = background == null ? paperImage : background.read(0);
            BufferedImage renderedInk = ink == null ? source.read(0) : ink;
            return new PageThumbnail(renderedInk, renderedPaper, paper, density);
        } finally {
            close();
        }
    }

    /** Off the EDT, release a queued preview or wait for its decoder to finish using the TIFF. */
    @Override
    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        if (source != null) {
            source.release();
        }
        if (background != null) {
            background.release();
        }
    }

    @Override
    protected void done() {
        sidebar.previewLoaded(this);
    }
}
