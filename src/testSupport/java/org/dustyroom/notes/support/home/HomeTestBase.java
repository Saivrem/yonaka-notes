package org.dustyroom.notes.support.home;

import org.dustyroom.notes.support.notebook.NotebookTestBase;

public abstract class HomeTestBase extends NotebookTestBase {
    protected final HomeSteps getHome() {
        return resource(HomeSteps.class, () -> new HomeSteps(getProfile(), resources));
    }
}
