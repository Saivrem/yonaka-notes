package org.dustyroom.notes.be.models;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** A staged TIFF version shared by the editor, snapshots and thumbnail readers. */
@RequiredArgsConstructor
final class TemporaryLayer {
    @Getter
    private final Path path;
    private int references = 1;

    synchronized void retain() {
        references++;
    }

    synchronized void release() {
        if (--references == 0) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException failure) {
                path.toFile().deleteOnExit();
            }
        }
    }
}
