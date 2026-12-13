package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.Publication;

@RequiredArgsConstructor
final class StagedNotebook {
    private final RecentNotebook entry;
    @Getter
    private Path staged;

    void stage() throws IOException {
        Path path = entry.getPath();
        if (!Files.isRegularFile(path) || !Objects.equals(entry.getStamp(), FileStamp.read(path))) {
            throw new IOException(I18n.text("home.changed"));
        }

        Path temporary = path.resolveSibling(".yonaka-delete-" + UUID.randomUUID());
        Files.move(path, temporary);
        staged = temporary;
        if (!Objects.equals(entry.getStamp(), FileStamp.read(staged))) {
            throw new IOException(I18n.text("home.changed"));
        }
    }

    void restore() throws IOException {
        if (staged == null) {
            return;
        }
        Publication.CREATE.publish(staged, entry.getPath());
        discard();
    }

    void discard() throws IOException {
        Files.delete(staged);
        staged = null;
    }
}
