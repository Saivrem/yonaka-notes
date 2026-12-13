package org.dustyroom.notes.fe;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;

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

    private static Map<String, String> cardText() {
        try {
            return ROOT.jsonMap("editor/home/cards.json", String.class);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    final HomePanelSteps home() {
        return resource(HomePanelSteps.class, () -> new HomePanelSteps(editor(), cardText()));
    }

    final HomeCardSteps cards() {
        return resource(HomeCardSteps.class, () -> new HomeCardSteps(cardText()));
    }

    final ControlSteps controls() {
        return resource(ControlSteps.class, () -> new ControlSteps(editor()));
    }
}
