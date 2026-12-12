package org.dustyroom.notes.support.page;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.stream.ImageInputStream;
import org.dustyroom.notes.be.io.TiffLayers;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.StoredPage;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.notebook.RasterChecks;

import static org.junit.jupiter.api.Assertions.*;

public final class SaveRevisions implements AutoCloseable {
    private final PageFixture pages;
    private final Path file;
    private final Notebook book;
    private final StoredPage original;
    private final List<Notebook> snapshots = new ArrayList<>();
    private final List<List<int[]>> ink = new ArrayList<>();

    SaveRevisions(PageFixture pages) {
        this.pages = pages;
        file = pages.file("source");
        book = pages.getBook();
        original = book.storedPage(2);
    }

    public void capture(String stroke) throws IOException {
        pages.draw(stroke);
        List<int[]> layers = new ArrayList<>();
        for (int i = 0; i < book.pageCount(); i++) {
            layers.add(RasterChecks.pixels(book.readPage(i)));
        }
        ink.add(layers);
        snapshots.add(book.snapshot());
    }

    public void publish(int revision) throws IOException {
        publishDetached(revision);
        book.acceptSavedSnapshot(snapshots.get(revision), Runnable::run);
    }

    public void publishDetached(int revision) throws IOException {
        NotebookDocuments.save(snapshots.get(revision), file, false);
    }

    public void failAndKeepOriginal(int revision) throws IOException {
        Notebook snapshot = snapshots.get(revision);
        byte[] initial = Files.readAllBytes(file);
        assertThrows(IOException.class, () -> NotebookDocuments.save(snapshot, pages.file("missing/save"), false));
        assertArrayEquals(initial, Files.readAllBytes(file));
    }

    public void assertOnDisk(int revision) throws IOException {
        List<int[]> expected = ink.get(revision);
        try (Notebook saved = TiffReader.open(file)) {
            assertEquals(expected.size(), saved.pageCount());
            for (int i = 0; i < saved.pageCount(); i++) {
                assertArrayEquals(expected.get(i), RasterChecks.pixels(saved.readPage(i)), "ink of page " + i);
            }
        }
    }

    public void assertOffsetsMoved() throws IOException {
        long old = snapshots.get(1).storedPage(2).getOffset();
        long published = TiffLayers.read(file).get(2).getInk();
        assertNotEquals(old, published, "The waiting snapshot must refer to the previous TIFF layout");
    }

    public void assertOriginalReleased() {
        assertThrows(IOException.class, () -> {
            try (ImageInputStream input = original.open(0)) {
                input.read();
            }
        }, "All owners of the original TIFF generation released it");
    }

    public void assertOriginalAvailable() throws IOException {
        pages.assertImage("multipage/page-2.png", original.read(0));
    }

    public boolean matches(int revision) {
        return book.matchesSnapshot(snapshots.get(revision));
    }

    @Override
    public void close() {
        snapshots.forEach(Notebook::close);
        snapshots.clear();
    }
}
