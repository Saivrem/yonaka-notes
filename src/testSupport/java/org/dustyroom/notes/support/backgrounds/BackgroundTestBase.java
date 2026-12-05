package org.dustyroom.notes.support.backgrounds;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.persistence.BackgroundEntry;
import org.dustyroom.notes.be.persistence.BackgroundLibrary;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.notebook.NotebookTestBase;
import org.dustyroom.notes.support.notebook.RasterChecks;

import static org.junit.jupiter.api.Assertions.*;

public abstract class BackgroundTestBase extends NotebookTestBase {
    protected final Path install(String fixture, String filename) throws IOException {
        Path target = workspace.resolve(filename);
        Files.createDirectories(target.getParent());
        return resources.copy("backgrounds/" + fixture, target);
    }

    protected final BackgroundLibrary library(String name) {
        return new BackgroundLibrary(workspace.resolve(name));
    }

    protected final BackgroundDetails details(String fixture) throws IOException {
        return resources.json("backgrounds/" + fixture + ".json", BackgroundDetails.class);
    }

    protected final void assertImportedOnce(BackgroundLibrary library, Path source) throws IOException {
        assertTrue(library.list().isEmpty());
        library.importImage(source);
        Path saved = library.list().getFirst();
        assertEquals(-1L, Files.mismatch(source, saved));
        Files.delete(source);
        assertEquals(List.of(saved), new BackgroundLibrary(library.getDirectory()).list());
    }

    protected final Notebook withBackground(BackgroundEntry entry, int width, int height) throws IOException {
        Notebook book = createNotebook(width, height);
        book.fitImagePaper(BackgroundLibrary.read(entry.getFile()), entry.getTitle());
        return book;
    }

    protected final void assertUndoRestoresBackground(Notebook book, String name) throws IOException {
        book.setPaper(0, Paper.DOTS);
        assertNull(book.paperName(0));
        book.undo();
        assertEquals(name, book.paperName(0));
        book.redo();
        assertNull(book.paperName(0));
        book.undo();
    }

    protected final Path save(Notebook book, String name, boolean saveAs) throws IOException {
        Path file = workspace.resolve(name);
        NotebookDocuments.save(book, file, saveAs);
        closeNotebook(book);
        return file;
    }

    protected final void assertOriginal(Notebook book, int page, String title, String fixture) throws IOException {
        assertEquals(title, book.paperName(page));
        RasterChecks.assertPixels(resources.image("backgrounds/" + fixture), book.readOriginal(page), title);
    }

    protected final void assertPreview(BackgroundEntry entry, int width, int height) throws IOException {
        BufferedImage preview = BackgroundLibrary.preview(entry.getFile(), width);
        assertEquals(width, preview.getWidth());
        assertEquals(height, preview.getHeight());
    }
}
