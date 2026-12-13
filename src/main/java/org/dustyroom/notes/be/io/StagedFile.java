package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.io.Writer;
import java.nio.file.CopyOption;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class StagedFile {
    public static void discardTemporary(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException failure) {
            file.toFile().deleteOnExit();
        }
    }

    public static void write(Path target, FileContent content, CopyOption... moveOptions) throws IOException {
        Path temporary = Files.createTempFile(target.toAbsolutePath().getParent(), ".yonaka-", ".tmp");
        try {
            try (Writer output = Files.newBufferedWriter(temporary)) {
                content.write(output);
            }
            Files.move(temporary, target, moveOptions);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
