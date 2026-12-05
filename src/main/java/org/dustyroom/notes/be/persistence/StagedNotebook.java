package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;
import java.util.UUID;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.i18n.I18n;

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
        Path path = entry.getPath();
        try {
            // Linking preserves the inode and claims the original name without replacing a new file.
            Files.createLink(path, staged);
        } catch (FileAlreadyExistsException occupied) {
            throw occupied;
        } catch (IOException | UnsupportedOperationException unavailable) {
            // Volumes such as FAT do not support hard links. Copy without replacement there.
            try {
                Files.copy(staged, path, LinkOption.NOFOLLOW_LINKS, StandardCopyOption.COPY_ATTRIBUTES);
            } catch (IOException failure) {
                failure.addSuppressed(unavailable);
                throw failure;
            }
        }
        discard();
    }

    void discard() throws IOException {
        Files.delete(staged);
        staged = null;
    }
}
