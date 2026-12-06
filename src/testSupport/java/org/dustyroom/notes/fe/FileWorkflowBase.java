package org.dustyroom.notes.fe;


abstract class FileWorkflowBase extends EditorTestBase {
    final FileSession editor() {
        return resource(FileSession.class, () -> new FileSession(this, workspace));
    }

    final SaveSteps saves() {
        return resource(SaveSteps.class, () -> new SaveSteps(editor()));
    }

    final WindowSteps window() {
        return resource(WindowSteps.class, () -> new WindowSteps(editor()));
    }

    final StartupSteps startup() {
        return resource(StartupSteps.class, () -> new StartupSteps(editor()));
    }

    final DraftSteps drafts() {
        return resource(DraftSteps.class, () -> new DraftSteps(editor()));
    }

    final SidebarSteps sidebar() {
        return resource(SidebarSteps.class, () -> new SidebarSteps(editor()));
    }

    final HomePanelSteps home() {
        return resource(HomePanelSteps.class, () -> new HomePanelSteps(editor()));
    }

    final HomeCardSteps cards() {
        return resource(HomeCardSteps.class, HomeCardSteps::new);
    }

    final ControlSteps controls() {
        return resource(ControlSteps.class, () -> new ControlSteps(editor()));
    }
}
