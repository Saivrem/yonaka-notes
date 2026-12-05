package org.dustyroom.notes.fe;

import java.nio.file.Path;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.JRootPane;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.support.ProfileTestBase;
import org.dustyroom.notes.support.persistence.LegacyImport;

abstract class EditorTestBase extends ProfileTestBase {
    final void installLegacyNotebook(Path file, Paper preset) throws Exception {
        resources.copy("persistence/user/page.tif", file);
        PaperStore papers = getProfile().papers();
        UUID id = LegacyImport.register(file, papers);
        papers.applyToNotebook(id, preset);
    }

    final Appearance createAppearance() {
        Appearance appearance = new Appearance(getProfile(), () -> false);
        own(appearance::close);
        return appearance;
    }

    final NotebookFiles installEditor(JRootPane root) {
        return NotebookWindow.installEditor(root, createAppearance());
    }

    final NotebookFiles installEditor(JRootPane root, Supplier<Path> open, Supplier<Path> save,
                                      Consumer<String> error, Supplier<SaveDecision> confirm, Runnable quit) {
        return NotebookWindow.installEditor(root, createAppearance(), getProfile().recent(), open, save, error, confirm, quit);
    }
}
