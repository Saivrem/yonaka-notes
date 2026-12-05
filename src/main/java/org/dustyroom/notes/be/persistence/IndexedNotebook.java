package org.dustyroom.notes.be.persistence;

import java.nio.file.Path;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
final class IndexedNotebook {
    private final Path path;
    private final String id;
    private final byte[] cover;
    private final long opened;
}
