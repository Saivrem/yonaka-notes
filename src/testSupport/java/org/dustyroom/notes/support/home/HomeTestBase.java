package org.dustyroom.notes.support.home;

import org.dustyroom.notes.support.notebook.NotebookTestBase;

public abstract class HomeTestBase extends NotebookTestBase {
    protected final HomeSteps home() {
        return resource(HomeSteps.class, () -> new HomeSteps(profile(), resources));
    }
}
