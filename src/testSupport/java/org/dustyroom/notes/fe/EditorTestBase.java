package org.dustyroom.notes.fe;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.JRootPane;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.support.ProfileTestBase;

abstract class EditorTestBase extends ProfileTestBase {
    final void installLegacyNotebook(Path file, Paper preset) throws Exception {
        try (InputStream input = Objects.requireNonNull(getClass().getResourceAsStream("/persistence/user/page.tif"))) {
            Files.copy(input, file);
        }
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file));
        PaperStore papers = getProfile().papers();
        UUID id = papers.identify(HexFormat.of().formatHex(digest));
        papers.applyToNotebook(id, preset);
    }

    final Appearance createAppearance() {
        return new Appearance(getProfile(), () -> false);
    }

    final NotebookFiles installEditor(JRootPane root) {
        return NotebookWindow.installEditor(root, createAppearance());
    }

    final NotebookFiles installEditor(JRootPane root, Supplier<Path> open, Supplier<Path> save,
                                      Consumer<String> error, Supplier<SaveDecision> confirm, Runnable quit) {
        return NotebookWindow.installEditor(root, createAppearance(), getProfile().recent(), open, save, error, confirm, quit);
    }
}
