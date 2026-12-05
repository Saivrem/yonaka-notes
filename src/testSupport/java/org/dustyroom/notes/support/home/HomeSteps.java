package org.dustyroom.notes.support.home;

import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.dustyroom.notes.be.io.TiffInfoWriter;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.models.NotebookPaper;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.be.persistence.RecentNotebooks.Entry;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.FixtureFiles;

import static org.junit.jupiter.api.Assertions.*;

public final class HomeSteps {
    private final NotebookProfile profile;
    private final FixtureFiles resources;
    private RecentNotebooks recent;

    HomeSteps(NotebookProfile profile, FixtureFiles resources) {
        this.profile = profile;
        this.resources = resources;
        recent = profile.recent();
    }

    public void reopenHistory() {
        recent = profile.recent();
    }

    private List<Entry> scan() throws IOException {
        return recent.entries(profile.directory());
    }

    public Entry firstScanned() throws IOException {
        return scan().getFirst();
    }

    public void hide(Entry card) throws IOException {
        recent.hide(card);
    }

    public void hideOldest() throws IOException {
        hide(recent.entries().getLast());
    }

    public void deleteNewest() throws IOException {
        delete(recent.entries().getFirst());
    }

    public void savePage(Entry card, int index) throws IOException {
        recent.savePage(card.id(), index);
    }

    public void refresh(Path file, Notebook book) throws IOException {
        recent.remember(file, book.id(), false);
    }

    public void assertScanned(String state) throws IOException {
        assertHistory(state, scan());
    }

    public void assertRecent(String state, NotebookInfo expected) throws IOException {
        List<Entry> entries = recent.entries();
        assertHistory(state, entries);
        for (Entry entry : entries) {
            assertNotNull(entry.cover(), entry.path().toString());
            assertEquals(expected, entry.details().info(), entry.path().toString());
        }
    }

    public record HiddenFile(Entry card, byte[] original, int savedPage) {}

    public HiddenFile hideDiscoveredNotebook(int page) throws IOException {
        Entry card = scan().getFirst();
        HiddenFile hidden = new HiddenFile(card, Files.readAllBytes(card.path()), page);
        recent.savePage(card.id(), page);
        recent.hide(card);
        return hidden;
    }

    public void assertStillHidden(HiddenFile hidden) throws IOException {
        assertHistory("hidden", scan());
        assertHistory("hidden", recent.entries());
        assertEquals(hidden.savedPage(), recent.savedPage(hidden.card().id()));
        assertArrayEquals(hidden.original(), Files.readAllBytes(hidden.card().path()));
    }

    public record Copies(Path original, Path copy, UUID id) {}

    public Copies saveSharedCopies(Notebook notebook, String originalName, String copyName) throws IOException {
        UUID id = profile.papers().identify("legacy-hash");
        profile.papers().applyToNotebook(id, Paper.GRID);
        notebook.setId(id);
        Copies copies = saveAndRememberCopies(notebook, originalName, copyName);
        recent.savePage(id, 2);
        return copies;
    }

    public Copies saveAndRememberCopies(Notebook notebook, String originalName, String copyName) throws IOException {
        Path original = save(notebook, originalName);
        Path duplicate = copy(original, copyName);
        remember(original, notebook);
        remember(duplicate, notebook);
        return new Copies(original, duplicate, notebook.id());
    }

    public Path save(Notebook notebook, String name) throws IOException {
        Path path = profile.directory().resolve(name);
        NotebookDocuments.save(notebook, path, false);
        return path;
    }

    public Path copy(Path source, String name) throws IOException {
        return Files.copy(source, source.resolveSibling(name));
    }

    public Path move(Path source, String name) throws IOException {
        return Files.move(source, source.resolveSibling(name));
    }

    public Path install(String fixture) throws IOException {
        return resources.copy("home/" + fixture, profile.directory().resolve(fixture));
    }

    public void damage(Path file) throws IOException {
        try (InputStream damaged = resources.open("home/damaged.tif")) {
            Files.write(file, damaged.readAllBytes());
        }
    }

    public void assertReplacementPreserved(Entry entry, int page) throws IOException {
        try (InputStream replacement = resources.open("home/damaged.tif")) {
            assertArrayEquals(replacement.readAllBytes(), Files.readAllBytes(entry.path()));
        }
        assertEquals(page, recent.savedPage(entry.id()));
        assertHistory("reopened", scan());
    }

    public void remember(Path file, Notebook book) throws IOException {
        recent.remember(file, book.id(), true);
    }

    public void delete(Entry entry) throws IOException {
        recent.delete(entry, profile.papers());
    }

    private void assertHistory(String state, List<Entry> entries) throws IOException {
        Map<String, List<String>> expected = resources.json("home/history.json", new TypeToken<Map<String, List<String>>>() {});
        List<Path> paths = expected.get(state)
                                   .stream()
                                   .map(profile.directory()::resolve)
                                   .toList();
        List<Path> actual = entries.stream()
                                   .map(Entry::path)
                                   .toList();
        assertEquals(paths, actual, state);
    }

    private record CopyState(boolean originalExists, boolean copyExists, int savedPage,
                             NotebookPaper paper, boolean importPresent) {}

    public void assertCopies(String state, Copies copies) throws IOException {
        UUID imported = profile.papers().findImport("legacy-hash");
        if (imported != null) {
            assertEquals(copies.id(), imported);
        }
        CopyState actual = new CopyState(Files.exists(copies.original()), Files.exists(copies.copy()), recent.savedPage(copies.id()),
                profile.papers().load(copies.id()), imported != null);
        resources.assertByExpected("home/" + state + ".json", CopyState.class, actual);
    }

    public NotebookInfo info(String fixture) throws IOException {
        return resources.json("home/" + fixture + ".json", NotebookInfo.class);
    }

    public Path saveWithMetadata(Notebook notebook, String name, NotebookInfo metadata) throws IOException {
        notebook.setId(metadata.id());
        Path file = save(notebook, name);
        TiffInfoWriter.save(file, notebook.info(), metadata);
        return file;
    }

    public void assertSaveAsRetainsOriginal(Notebook opened, NotebookInfo originalInfo, Path original) throws IOException {
        Path target = original.resolveSibling("save-as.tiff");
        NotebookDocuments.save(opened, target, true);
        assertNotEquals(originalInfo.id(), opened.id());
        assertInfo(originalInfo.withId(opened.id()), target);
        assertInfo(originalInfo, original);
    }

    public void assertInfo(NotebookInfo expected, Path path) throws IOException {
        assertEquals(expected, TiffReader.details(path).info(), path.toString());
    }

    private record Mark(int x, int y, int argb) {}

    public void markPages(Notebook notebook) throws IOException {
        List<Mark> marks = resources.json("home/pages.json", new TypeToken<List<Mark>>() {});
        for (int index = 0; index < marks.size(); index++) {
            if (index > 0) {
                notebook.appendWithSamePaper();
            }
            Mark mark = marks.get(index);
            notebook.page().setRGB(mark.x(), mark.y(), mark.argb());
        }
    }

    public void assertRejectedEditPreservesFile(Path path, NotebookInfo stale, NotebookInfo replacement) throws IOException {
        byte[] saved = Files.readAllBytes(path);
        assertThrows(IOException.class, () -> TiffInfoWriter.save(path, stale, replacement));
        assertArrayEquals(saved, Files.readAllBytes(path));
    }
}
