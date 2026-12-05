package org.dustyroom.notes.fe;

import java.io.IOException;
import javax.swing.SwingWorker;
import lombok.Getter;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.StoredPage;

final class ThumbnailLoader extends SwingWorker<PageThumbnail, Void> {
    private final PageSidebar sidebar;
    private final StoredPage source;
    private final StoredPage background;
    private final Paper paper;
    private final int density;
    @Getter
    private final int index;
    @Getter
    private final int generation;

    ThumbnailLoader(PageSidebar sidebar, Notebook notebook, int index, int generation) {
        this.sidebar = sidebar;
        this.index = index;
        this.generation = generation;
        source = notebook.storedPage(index);
        background = notebook.storedBackground(index);
        paper = notebook.paper(index);
        density = notebook.density(index);
    }

    @Override
    protected PageThumbnail doInBackground() throws IOException {
        return new PageThumbnail(source.read(0), background == null ? null : background.read(0), paper, density);
    }

    @Override
    protected void done() {
        sidebar.previewLoaded(this);
    }
}
