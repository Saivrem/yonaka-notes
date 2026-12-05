package org.dustyroom.notes.be.models;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.dustyroom.notes.support.FixtureFiles;

import static org.junit.jupiter.api.Assertions.*;

final class ArchiveFixture implements AutoCloseable {
    private final InkEdit edit = new InkEdit(0, 1);
    private final ArchiveSpec spec;
    private final BufferedImage image;
    private final int[] before;
    private int[] changed;
    private InkArchive archive;

    ArchiveFixture(String name, int type) throws IOException {
        spec = FixtureFiles.ROOT.json("pages/archive/" + name + ".json", ArchiveSpec.class);
        image = new BufferedImage(spec.getWidth(), spec.getHeight(), type);
        before = samples();
    }

    void capture(boolean opaque) {
        for (int[] point : spec.getPoints()) {
            edit.capture(image, point[0], point[1]);
            if (opaque) {
                image.setRGB(point[0], point[1], -1);
            } else {
                image.getRaster().setSample(point[0], point[1], spec.getBand(), spec.getValue());
            }
        }
        changed = samples();
        assertTrue(edit.finish(image));
    }

    void spill() {
        edit.spill(Runnable::run);
    }

    void replay(boolean redo) throws IOException {
        assertFalse(edit.applyResident(image, redo));
        edit.prepareReplay(image, redo).accept(image);
    }

    void assertOriginal() {
        assertArrayEquals(before, samples());
    }

    void assertChanged() {
        assertArrayEquals(changed, samples());
    }

    Path corruptArchive() throws IOException {
        archive = edit.writeArchive();
        Path path = archive.getFile();
        byte[] contents = Files.readAllBytes(path);
        contents[30] ^= 1;
        Files.write(path, contents);
        return path;
    }

    void readArchive() throws IOException {
        archive.read(image, false).accept(image);
    }

    static void undoResident(Notebook book, int count) throws IOException {
        for (int i = 0; i < count; i++) {
            assertTrue(book.replayActiveInk(false));
        }
    }

    static void awaitSpill(Notebook book) {
        assertTimeoutPreemptively(Duration.ofSeconds(10), () -> {
            while (book.replayActiveInk(false)) {
                book.redo();
                Thread.sleep(10);
            }
        });
    }

    private int[] samples() {
        return image.getRaster().getPixels(0, 0, image.getWidth(), image.getHeight(), (int[]) null);
    }

    @Override
    public void close() {
        if (archive != null) {
            archive.close();
        }
        edit.discard(Runnable::run);
    }
}
