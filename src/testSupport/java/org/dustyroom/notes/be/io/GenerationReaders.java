package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.imageio.stream.ImageInputStream;

import static org.junit.jupiter.api.Assertions.*;

public final class GenerationReaders {
    private final Path file;
    private final byte[] expected;

    public GenerationReaders(Path file) throws IOException {
        this.file = file;
        expected = Files.readAllBytes(file);
    }

    public void assertIndependentReadsAfterRemoval() throws IOException {
        TiffGeneration generation = new TiffGeneration(file);
        try (generation) {
            generation.pin();
            Files.delete(file);
            generation.pin();
            try (ImageInputStream first = generation.open(0); ImageInputStream second = generation.open(0)) {
                first.seek(expected.length - 1);
                assertEquals(Byte.toUnsignedInt(expected[0]), second.readUnsignedByte());
                assertEquals(Byte.toUnsignedInt(expected[expected.length - 1]), first.readUnsignedByte());
                second.seek(0);
                assertContents(second);
            }
        }
        assertThrows(IOException.class, () -> generation.open(0));
        assertThrows(IOException.class, generation::pin);
    }

    public void assertLastReaderSurvivesInterruption() throws Exception {
        TiffGeneration generation = new TiffGeneration(file);
        try (ImageInputStream last = releaseOwner(generation)) {
            try (ImageInputStream first = generation.open(0);
                 ExecutorService worker = Executors.newSingleThreadExecutor()) {
                worker.submit(() -> {
                    Thread.currentThread().interrupt();
                    return first.read();
                }).get(5, TimeUnit.SECONDS);
            }
            assertContents(last);
        }
        assertThrows(IOException.class, () -> generation.open(0));
    }

    private ImageInputStream releaseOwner(TiffGeneration generation) throws IOException {
        try (generation) {
            generation.pin();
            Files.delete(file);
            return generation.open(0);
        }
    }

    private void assertContents(ImageInputStream stream) throws IOException {
        byte[] actual = new byte[expected.length];
        stream.readFully(actual);
        assertArrayEquals(expected, actual);
    }
}
