package org.dustyroom.notes.be.persistence;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.be.utils.RasterImages;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class BackgroundLibraryTest {
    @Test
    void importsOnceAndKeepsBothImageAndUnicodeNameInTiff(@TempDir Path directory) throws Exception {
        BackgroundLibrary library = new BackgroundLibrary(directory.resolve("backgrounds"));
        assertTrue(library.list().isEmpty());
        Path source = directory.resolve("漢字 прописи.png");
        ImageIO.write(RasterImages.filled(8, 4, Color.BLUE), "PNG", source.toFile());
        library.importImage(source);
        Path saved = library.list().getFirst();
        assertArrayEquals(Files.readAllBytes(source), Files.readAllBytes(saved));
        Files.delete(source);

        Path target = directory.resolve("book.tif");
        Path entry = new BackgroundLibrary(library.directory()).list().getFirst();
        String name = BackgroundLibrary.name(entry);
        try (Notebook book = Notebook.blank(12, 10)) {
            book.fitImagePaper(BackgroundLibrary.read(entry), name);
            book.setPaper(0, Paper.DOTS);
            assertNull(book.paperName(0));
            book.undo();
            assertEquals(name, book.paperName(0));
            book.redo();
            assertNull(book.paperName(0));
            book.undo();
            book.appendWithSamePaper();
            assertEquals(name, book.paperName(1));
            NotebookDocuments.save(book, target, true);
        }
        Files.delete(saved);
        try (Notebook book = TiffReader.open(target)) {
            assertEquals("漢字 прописи", book.paperName(0));
            assertEquals("漢字 прописи", book.paperName(1));
            assertEquals(Color.BLUE.getRGB(), book.readOriginal(1).getRGB(2, 2));
            book.fitImagePaper(RasterImages.filled(3, 2, Color.RED), "A");
            NotebookDocuments.save(book, target, false);
        }
        try (Notebook book = TiffReader.open(target)) {
            assertEquals("A", book.paperName(0));
            assertEquals(name, book.paperName(1));
        }
    }

    @Test
    void rejectsUnreadableFilesAndNameCollisionsWithoutReplacingExistingImages(@TempDir Path directory) throws Exception {
        BackgroundLibrary library = new BackgroundLibrary(directory.resolve("backgrounds"));
        Path good = directory.resolve("Sheet.png");
        Path duplicate = directory.resolve("sheet.gif");
        Path bad = Files.writeString(directory.resolve("damaged.jpg"), "not an image");
        BufferedImage blue = RasterImages.filled(2, 2, Color.BLUE);
        ImageIO.write(blue, "PNG", good.toFile());
        Files.copy(good, duplicate);
        library.importImage(good);
        assertThrows(IOException.class, () -> library.importImage(duplicate));
        assertThrows(IOException.class, () -> library.importImage(bad));
        assertEquals(List.of(library.directory().resolve("Sheet.png")), library.list());
    }
}
