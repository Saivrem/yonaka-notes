package org.dustyroom.notes.be.models;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** A staged TIFF version shared by the live layer and draft snapshots. */
@RequiredArgsConstructor
final class TemporaryLayer {
    @Getter
    private final Path path;
    private int references = 1;

    synchronized TemporaryLayer retain() {
        references++;
        return this;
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
