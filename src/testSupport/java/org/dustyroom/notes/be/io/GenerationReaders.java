package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.stream.ImageInputStream;

import static org.junit.jupiter.api.Assertions.*;

public final class GenerationReaders {
    private final Path file;
    private final byte[] expected;

    public GenerationReaders(Path file) throws IOException {
        this.file = file;
        expected = Files.readAllBytes(file);
    }

    public void assertIndependentReadsAfterRemoval(long limit) throws IOException {
        TiffGeneration generation = new TiffGeneration(file);
        try (generation) {
            generation.pin(file, limit);
            Files.delete(file);
            try (ImageInputStream first = generation.open(0); ImageInputStream second = generation.open(0)) {
                first.seek(expected.length - 1);
                assertEquals(Byte.toUnsignedInt(expected[0]), second.readUnsignedByte());
                assertEquals(Byte.toUnsignedInt(expected[expected.length - 1]), first.readUnsignedByte());
                second.seek(0);
                byte[] actual = new byte[expected.length];
                second.readFully(actual);
                assertArrayEquals(expected, actual);
            }
        }
        assertThrows(IOException.class, () -> generation.open(0));
        assertThrows(IOException.class, generation::pin);
    }
}
