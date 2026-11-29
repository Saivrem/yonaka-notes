package org.dustyroom.notes.be.io;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.models.NotebookCover;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class HomeNotebookTest {
    @TempDir Path directory;

    @Test
    void copiedNotebookRetainsMetadataAndPagesInAnEmptyProfile() throws Exception {
        Path original = directory.resolve("original.tiff");
        Notebook book = Notebook.blank(45, 60);
        book.page().setRGB(2, 3, Color.RED.getRGB());
        book.appendWithSamePaper();
        book.page().setRGB(4, 5, Color.BLUE.getRGB());
        NotebookDocuments.save(book, original, false);
        NotebookInfo info = new NotebookInfo(book.id(), "  字 <&>  ", "Строка 1\nLine 2\r\n ", NotebookCover.INDIGO);
        TiffInfoWriter.save(original, book.info(), info);
        Path copy = Files.copy(original, directory.resolve("copy.tif"));
        RecentNotebooks recent = new RecentNotebooks(directory.resolve("fresh/home.sqlite3"));
        assertTrue(recent.entries().isEmpty());
        try (Notebook opened = TiffReader.open(copy, new PaperStore(directory.resolve("fresh/settings.sqlite3")))) {
            assertEquals(info, opened.info());
            assertEquals(2, opened.pageCount());
            assertEquals(Color.RED.getRGB(), opened.readPage(0).getRGB(2, 3));
            assertEquals(Color.BLUE.getRGB(), opened.readPage(1).getRGB(4, 5));
            NotebookDocuments.save(opened, copy, false);
            assertEquals(info, TiffReader.details(copy).info());
            Path other = directory.resolve("save-as.tiff");
            NotebookDocuments.save(opened, other, true);
            assertNotEquals(info.id(), opened.id());
            assertEquals(info.withId(opened.id()), TiffReader.details(other).info());
            assertEquals(info, TiffReader.details(original).info());
        }
    }

    @Test
    void editingForeignTiffPreservesSixteenBitSamplesAndRejectsStaleEdits() throws Exception {
        BufferedImage image = new BufferedImage(4, 3, BufferedImage.TYPE_USHORT_GRAY);
        image.getRaster().setSample(1, 2, 0, 45678);
        Path path = directory.resolve("foreign.tif");
        assertTrue(ImageIO.write(image, "TIFF", path.toFile()));
        NotebookInfo blank = new NotebookInfo(null, "", "");
        assertEquals(blank, TiffReader.details(path).info());
        NotebookInfo info = new NotebookInfo(UUID.randomUUID(), "Imported", "Grayscale", NotebookCover.OCHRE);
        TiffInfoWriter.save(path, blank, info);
        assertEquals(info, TiffReader.details(path).info());
        assertEquals(45678, ImageIO.read(path.toFile()).getRaster().getSample(1, 2, 0));
        byte[] saved = Files.readAllBytes(path);
        assertThrows(IOException.class, () -> TiffInfoWriter.save(path, blank, info));
        assertArrayEquals(saved, Files.readAllBytes(path));
    }

    @Test
    void homeHidesMissingPathsAndReadsMovedAndRestoredNotebooks() throws Exception {
        Path first = directory.resolve("first.tif");
        Notebook book = Notebook.blank(8, 10);
        NotebookInfo info = new NotebookInfo(book.id(), "Sketches", "Travel notes", NotebookCover.FOREST);
        book.loadInfo(info);
        NotebookDocuments.save(book, first, false);
        Path copy = Files.copy(first, directory.resolve("duplicate.tif"));
        Path db = directory.resolve("profile/home.sqlite3");
        RecentNotebooks recent = new RecentNotebooks(db);
        recent.remember(first, book.id(), true);
        recent.remember(copy, book.id(), true);
        recent.remember(first, book.id(), false);
        List<RecentNotebooks.Entry> entries = new RecentNotebooks(db).entries();
        assertEquals(List.of(copy, first), entries.stream().map(RecentNotebooks.Entry::path).toList());
        assertNotNull(entries.getFirst().cover());
        Path moved = Files.move(first, directory.resolve("moved.tif"));
        assertEquals(List.of(copy), recent.entries().stream().map(RecentNotebooks.Entry::path).toList());
        try (Notebook reopened = TiffReader.open(moved)) {
            assertEquals(info, reopened.info());
            recent.remember(moved, reopened.id(), true);
        }
        assertEquals(List.of(moved, copy), recent.entries().stream().map(RecentNotebooks.Entry::path).toList());
        assertEquals(info, recent.entries().getFirst().details().info());

        Files.move(moved, first);
        assertEquals(List.of(copy, first), recent.entries().stream().map(RecentNotebooks.Entry::path).toList());
        assertEquals(info, recent.entries().getLast().details().info());
    }
}
