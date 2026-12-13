package org.dustyroom.notes.support.page;

import java.io.IOException;
import org.dustyroom.notes.support.notebook.NotebookTestBase;

public abstract class PageTestBase extends NotebookTestBase {
    protected final SaveRevisions revisions(PageFixture pages) {
        return resource(SaveRevisions.class, () -> new SaveRevisions(pages));
    }

    protected final PageFixture pages(String name) throws IOException {
        PageFixture pages = resource(PageFixture.class, () -> new PageFixture(workspace));
        pages.start(name);
        return pages;
    }
}
