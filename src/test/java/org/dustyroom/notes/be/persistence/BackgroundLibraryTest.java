package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.support.backgrounds.BackgroundDetails;
import org.dustyroom.notes.support.backgrounds.BackgroundTestBase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BackgroundLibraryTest extends BackgroundTestBase {
    @Test
    void skipsOnlyUnreadableMetadataWhenListing() throws Exception {
        BackgroundLibrary library = library("images");
        Path metadata = install("broken.properties", "images/broken.png.properties");
        Path good = Files.createFile(library.getDirectory().resolve("good.png"));
        Path broken = Files.createFile(library.getDirectory().resolve("broken.png"));

        assertEquals(List.of(new BackgroundEntry(good, "good", "")), library.entries());
        assertThrows(IOException.class, () -> BackgroundLibrary.details(broken));
        resources.assertBytes("backgrounds/broken.properties", metadata);
    }

    @Test
    void importsOnceAndKeepsBothImageAndUnicodeNameInTiff() throws Exception {
        BackgroundLibrary library = library("backgrounds");
        String name = "漢字 прописи";
        assertImportedOnce(library, install("blue.png", name + ".png"));
        BackgroundEntry entry = new BackgroundLibrary(library.getDirectory()).entries().getFirst();
        Notebook book = withBackground(entry, 12, 10);
        assertUndoRestoresBackground(book, name);
        book.appendWithSamePaper();
        assertEquals(name, book.paperName(1));
        Path file = save(book, "book.tif", true);
        Files.delete(entry.getFile());

        Notebook reopened = openNotebook(file);
        assertOriginal(reopened, 0, name, "blue.png");
        assertOriginal(reopened, 1, name, "blue.png");
        reopened.fitImagePaper(resources.image("backgrounds/replacement.png"), "A");
        save(reopened, "book.tif", false);

        Notebook edited = openNotebook(file);
        assertOriginal(edited, 0, "A", "replacement.png");
        assertOriginal(edited, 1, name, "blue.png");
    }

    @Test
    void plainPairTravelsBetweenLibrariesAndSurvivesRemovalInSavedNotebook() throws Exception {
        BackgroundLibrary original = library("original");
        Path image = install("guide.png", "original/practice.png");
        BackgroundEntry legacy = original.entries().getFirst();
        assertEquals(details("legacy"), BackgroundDetails.of(legacy));
        BackgroundDetails edited = details("practice");
        original.save(legacy, edited.getTitle(), edited.getDescription());
        resources.assertBytes("backgrounds/guide.png", image);
        assertThrows(IOException.class, () -> original.save(legacy, "Stale", ""));
        assertThrows(IOException.class, () -> original.remove(legacy));

        BackgroundLibrary copy = library("copied");
        copy.importImage(image);
        BackgroundEntry imported = copy.entries().getFirst();
        assertEquals(edited, BackgroundDetails.of(imported));
        assertPreview(imported, 160, 80);
        Path file = save(withBackground(imported, 64, 32), "book.tif", true);

        copy.remove(imported);
        assertTrue(copy.entries().isEmpty());
        assertFalse(Files.exists(copy.getDirectory().resolve("practice.png.properties")));
        assertOriginal(openNotebook(file), 0, edited.getTitle(), "guide.png");
    }

    @Test
    void rejectsUnreadableFilesAndNameCollisionsWithoutReplacingExistingImages() throws Exception {
        BackgroundLibrary library = library("backgrounds");
        Path good = install("blue.png", "Sheet.png");
        Path duplicate = install("blue.png", "sheet.gif");
        Path bad = install("damaged.jpg", "damaged.jpg");

        library.importImage(good);
        assertThrows(IOException.class, () -> library.importImage(duplicate));
        assertThrows(IOException.class, () -> library.importImage(bad));
        Path stored = library.getDirectory().resolve("Sheet.png");
        assertEquals(List.of(stored), library.list());
        resources.assertBytes("backgrounds/blue.png", stored);
    }
}
