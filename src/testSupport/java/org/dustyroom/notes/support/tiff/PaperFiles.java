package org.dustyroom.notes.support.tiff;

import java.awt.Color;
import java.awt.Point;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.FixtureFiles;
import org.dustyroom.notes.support.persistence.LegacyImport;

import static org.dustyroom.notes.support.notebook.RasterChecks.assertJpegColor;
import static org.junit.jupiter.api.Assertions.*;

public final class PaperFiles {
    private final Path directory;
    private final Path renamed;
    private final Path copy;
    private final PaperStore legacy;
    private final Map<Path, Integer> guides = new HashMap<>();
    private UUID importedId;
    private int edge;
    private static final Point MARK = new Point(48, 48);

    public PaperFiles(Path directory, PaperStore legacy) {
        this.directory = directory;
        this.legacy = legacy;
        renamed = directory.resolve("renamed.tif");
        copy = directory.resolve("copy.tif");
    }

    public Notebook importAndRename(String fixture) throws IOException {
        Path source = FixtureFiles.ROOT.copy(fixture, directory.resolve("source.tif"));
        importedId = LegacyImport.register(source, legacy);
        legacy.set(importedId, 0, Paper.GRID);
        Files.move(source, renamed);
        return TiffReader.open(renamed, legacy);
    }

    public void assertImported(Notebook book, String fixture) throws IOException {
        FixtureFiles.ROOT.assertBytes(fixture, renamed);
        assertEquals(importedId, book.getId());
        assertEquals(Paper.GRID, book.paper(0));
    }

    public void markGridPage(Notebook book) throws IOException {
        book.append();
        book.applyPaper(Paper.RULED);
        book.setPaper(1, Paper.GRID);
        book.draw(MARK, MARK, 5);
        edge = book.getPage().getRGB(50, 49);
        assertTrue((edge >>> 24) > 0 && (edge >>> 24) < 255, "Antialiased edge");
        book.append();
    }

    public void saveOriginal(Notebook book) throws IOException {
        NotebookDocuments.save(book, renamed, false);
        assertEquals(importedId, book.getId());
    }

    public void assertFailedSaveAsKeepsIdentity(Notebook book) {
        assertThrows(IOException.class, () -> NotebookDocuments.save(book, directory.resolve("missing/copy.tif"), true));
        assertEquals(importedId, book.getId());
    }

    public void saveCopy(Notebook book) throws IOException {
        NotebookDocuments.save(book, copy, true);
        assertNotEquals(importedId, book.getId());
    }

    public void eraseAndAppendInPortableCopies() throws IOException {
        Path missing = directory.resolve("absent/settings.sqlite3");
        for (Path file : List.of(renamed, copy)) {
            try (Notebook book = TiffReader.open(file, new PaperStore(missing))) {
                FixtureFiles.ROOT.assertByExpected("tiff/paper-after-copy.json", PaperLayout.class, PaperLayout.read(book));
                book.select(1);
                assertNull(book.cachedBackground(1));
                int guide = book.readBackground(1).getRGB(MARK.x, MARK.y);
                assertNotEquals(Color.WHITE.getRGB(), guide);
                assertEquals(Color.BLACK.getRGB(), book.getPage().getRGB(MARK.x, MARK.y));
                assertEquals(edge, book.getPage().getRGB(50, 49));

                book.erase(MARK, MARK, 9);
                assertEquals(0, book.getPage().getRGB(MARK.x, MARK.y));
                assertEquals(guide, book.readBackground(1).getRGB(MARK.x, MARK.y));
                assertNull(book.cachedBackground(1));
                book.append();
                assertEquals(Paper.RULED, book.paper(3));
                NotebookDocuments.save(book, file, false);
                guides.put(file, guide);
            }
        }
        assertFalse(Files.exists(missing));
    }

    public void assertBothReadableInStandardViewer() throws IOException {
        for (Path file : List.of(renamed, copy)) {
            assertViewerPages(file, guides.get(file));
        }
    }

    private static void assertViewerPages(Path file, int guide) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(file.toFile())) {
            ImageReader reader = ImageIO.getImageReaders(input).next();
            try {
                reader.setInput(input);
                assertEquals(4, reader.getNumImages(true));
                assertJpegColor(guide, reader.read(1).getRGB(MARK.x, MARK.y), 12);
                assertJpegColor(Color.WHITE.getRGB(), reader.read(3).getRGB(5, 5), 4);
            } finally {
                reader.dispose();
            }
        }
    }

    public static void assertGuideSurvivesEviction(Notebook book) throws IOException {
        FixtureFiles.ROOT.assertByExpected("tiff/paper-after-eviction.json", PaperLayout.class, PaperLayout.read(book));
        assertNull(book.cachedBackground(0));
        int guide = book.readBackground(0).getRGB(48, 26);
        assertNotEquals(Color.WHITE.getRGB(), guide);
        book.select(2);
        book.select(0);
        assertEquals(guide, book.readBackground(0).getRGB(48, 26));
        assertNull(book.cachedBackground(0));
        assertEquals(0, book.getPage().getRGB(48, 26));
        assertFalse(book.isModified());
    }
}
