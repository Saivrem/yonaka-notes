package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.imageio.stream.ImageInputStream;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.persistence.FileStamp;
import org.dustyroom.notes.support.persistence.DestinationFiles;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.junit.jupiter.api.Assertions.*;

public final class GenerationReaders {
    private final Path file;
    private final byte[] expected;
    private Path captured;

    public GenerationReaders(Path file) throws IOException {
        this.file = file;
        expected = Files.readAllBytes(file);
    }

    public void rejectReplacementDuringCapture(String layout, String fixture) throws IOException {
        Path requested = file;
        if (layout.equals("file-link")) {
            DestinationFiles paths = new DestinationFiles(file.getParent(), file.getFileName().toString(), "alias.tif");
            paths.prepare(layout);
            requested = paths.getRequested();
        }
        try (TiffGeneration generation = new TiffGeneration(requested)) {
            FileStamp before = FileStamp.read(requested.toRealPath());
            // Replace the source between the version check and the first read, without relying on timing.
            replaceSource(fixture);
            IOException failure = assertThrows(IOException.class, () -> generation.capture(before));
            assertEquals(I18n.text("file.changedDuringOpen"), failure.getMessage());
            captured = generation.readPath();
        }
        ROOT.assertBytes(fixture, requested);
    }

    public Notebook replaceBeforeDecoding(String fixture) throws IOException {
        try (TiffGeneration generation = new TiffGeneration(file)) {
            generation.capture(FileStamp.read(file.toRealPath()));
            captured = generation.readPath();
            replaceSource(fixture);
            return TiffReader.decode(generation, null);
        }
    }

    private void replaceSource(String fixture) throws IOException {
        Path replacement = ROOT.copy(fixture, file.resolveSibling("replacement.tif"));
        Files.move(replacement, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    public void assertCaptureReleased() {
        assertNotEquals(file, captured);
        assertTrue(Files.notExists(captured), "The captured TIFF must be released");
    }

    public void rejectInvalidCapture() throws IOException {
        try (TiffGeneration generation = new TiffGeneration(file)) {
            FileStamp before = FileStamp.read(file);
            IOException failure = assertThrows(IOException.class, () -> generation.capture(before));
            assertEquals(I18n.text("error.byteOrder"), failure.getMessage());
            assertEquals(file, generation.readPath());
        }
    }

    public void rejectInvalidDecoderInput(Path invalid) throws IOException {
        try (TiffGeneration generation = new TiffGeneration(file)) {
            generation.capture(FileStamp.read(file.toRealPath()));
            captured = generation.readPath();
            Files.copy(invalid, captured, StandardCopyOption.REPLACE_EXISTING);
            ImageInputStream input = generation.open(0);
            assertThrows(IOException.class, () -> new TiffSource(input));
        }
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
