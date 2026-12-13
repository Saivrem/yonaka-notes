package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** The permission to replace a directory entry is fixed when the user chooses the name. */
public enum Publication {
    CREATE, REPLACE;

    /** The caller removes any remaining staging file after publication. */
    public void publish(Path staged, Path target) throws IOException {
        if (this == REPLACE) {
            Files.move(staged, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return;
        }
        try {
            // ATOMIC_MOVE alone can silently replace a file created since the Save dialog.
            Files.createLink(target, staged);
        } catch (FileAlreadyExistsException occupied) {
            throw occupied;
        } catch (IOException | UnsupportedOperationException unavailable) {
            // Volumes such as FAT do not support hard links. Copy without replacement there.
            try {
                Files.copy(staged, target, LinkOption.NOFOLLOW_LINKS, StandardCopyOption.COPY_ATTRIBUTES);
            } catch (IOException failure) {
                failure.addSuppressed(unavailable);
                throw failure;
            }
        }
    }
}
