package org.dustyroom.notes.support.home;

import java.awt.Point;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.dustyroom.notes.be.io.TiffInfoWriter;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.be.persistence.RecentNotebook;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.FixtureFiles;
import org.dustyroom.notes.support.notebook.RasterChecks;
import org.dustyroom.notes.support.persistence.DestinationFiles;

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

    private List<RecentNotebook> scan() throws IOException {
        return recent.entries(profile.getDirectory());
    }

    public RecentNotebook firstScanned() throws IOException {
        return scan().getFirst();
    }

    public void hide(RecentNotebook card) throws IOException {
        recent.hide(card);
    }

    public void hideOldest() throws IOException {
        hide(recent.entries().getLast());
    }

    public void deleteNewest() throws IOException {
        delete(recent.entries().getFirst());
    }

    public void savePage(RecentNotebook card, int index) throws IOException {
        recent.savePage(card.getId(), index);
    }

    public void refresh(Path file, Notebook book) throws IOException {
        recent.remember(file, book.getId(), false);
    }

    public void indexLinkTo(Path file) throws IOException {
        DestinationFiles names = new DestinationFiles(profile.getDirectory(), file.getFileName().toString(), "alias.tif");
        names.prepare("file-link");
        assertHistory("linked", scan());
    }

    public void drawAndSave(Path file, Notebook book) throws IOException {
        BufferedImage page = book.getPage();
        book.draw(new Point(), new Point(page.getWidth() - 1, page.getHeight() - 1), 4);
        NotebookDocuments.save(book, file, false);
        refresh(file, book);
    }

    public void assertLinkedCovers(Copies copies) throws IOException {
        List<RecentNotebook> entries = scan();
        assertHistory("linked", entries);
        BufferedImage changed = TiffReader.cover(copies.getOriginal(), 160);
        BufferedImage original = TiffReader.cover(copies.getCopy(), 160);
        assertFalse(Arrays.equals(RasterChecks.pixels(original), RasterChecks.pixels(changed)));
        for (RecentNotebook entry : entries) {
            Path path = entry.getPath();
            BufferedImage expected = path.equals(copies.getCopy()) ? original : changed;
            RasterChecks.assertPixels(expected, entry.getCover(), path.toString());
        }
    }

    public void assertScanned(String state) throws IOException {
        assertHistory(state, scan());
    }

    public void assertRecent(String state, NotebookInfo expected) throws IOException {
        List<RecentNotebook> entries = recent.entries();
        assertHistory(state, entries);
        for (RecentNotebook entry : entries) {
            assertNotNull(entry.getCover(), entry.getPath().toString());
            assertEquals(expected, entry.getDetails().getInfo(), entry.getPath().toString());
        }
    }

    public HiddenFile hideDiscoveredNotebook(int page) throws IOException {
        RecentNotebook card = scan().getFirst();
        HiddenFile hidden = new HiddenFile(card, Files.readAllBytes(card.getPath()), page);
        recent.savePage(card.getId(), page);
        recent.hide(card);
        return hidden;
    }

    public void assertStillHidden(HiddenFile hidden) throws IOException {
        assertHistory("hidden", scan());
        assertHistory("hidden", recent.entries());
        assertEquals(hidden.getSavedPage(), recent.savedPage(hidden.getCard().getId()));
        assertArrayEquals(hidden.getOriginal(), Files.readAllBytes(hidden.getCard().getPath()));
    }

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
        return new Copies(original, duplicate, notebook.getId());
    }

    public Path save(Notebook notebook, String name) throws IOException {
        Path path = profile.getDirectory().resolve(name);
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
        return resources.copy("home/" + fixture, profile.getDirectory().resolve(fixture));
    }

    public void damage(Path file) throws IOException {
        try (InputStream damaged = resources.open("home/damaged.tif")) {
            Files.write(file, damaged.readAllBytes());
        }
    }

    public void assertReplacementPreserved(RecentNotebook entry, int page) throws IOException {
        try (InputStream replacement = resources.open("home/damaged.tif")) {
            assertArrayEquals(replacement.readAllBytes(), Files.readAllBytes(entry.getPath()));
        }
        assertEquals(page, recent.savedPage(entry.getId()));
        assertHistory("reopened", scan());
    }

    public void remember(Path file, Notebook book) throws IOException {
        recent.remember(file, book.getId(), true);
    }

    public void delete(RecentNotebook entry) throws IOException {
        recent.delete(entry, profile.papers());
    }

    private void assertHistory(String state, List<RecentNotebook> entries) throws IOException {
        Map<String, List<String>> expected = resources.jsonListMap("home/history.json", String.class);
        List<Path> paths = expected.get(state)
                                   .stream()
                                   .map(profile.getDirectory()::resolve)
                                   .toList();
        List<Path> actual = entries.stream()
                                   .map(RecentNotebook::getPath)
                                   .toList();
        assertEquals(paths, actual, state);
    }

    public void assertCopies(String state, Copies copies) throws IOException {
        UUID imported = profile.papers().findImport("legacy-hash");
        if (imported != null) {
            assertEquals(copies.getId(), imported);
        }
        CopyState actual = new CopyState(Files.exists(copies.getOriginal()), Files.exists(copies.getCopy()), recent.savedPage(copies.getId()),
                profile.papers().load(copies.getId()), imported != null);
        resources.assertByExpected("home/" + state + ".json", CopyState.class, actual);
    }

    public NotebookInfo info(String fixture) throws IOException {
        return resources.json("home/" + fixture + ".json", NotebookInfo.class);
    }

    public Path saveWithMetadata(Notebook notebook, String name, NotebookInfo metadata) throws IOException {
        notebook.setId(metadata.getId());
        Path file = save(notebook, name);
        TiffInfoWriter.save(file, notebook.getInfo(), metadata);
        return file;
    }

    public void assertSaveAsRetainsOriginal(Notebook opened, NotebookInfo originalInfo, Path original) throws IOException {
        Path target = original.resolveSibling("save-as.tiff");
        NotebookDocuments.save(opened, target, true);
        assertNotEquals(originalInfo.getId(), opened.getId());
        assertInfo(originalInfo.withId(opened.getId()), target);
        assertInfo(originalInfo, original);
    }

    public void assertInfo(NotebookInfo expected, Path path) throws IOException {
        assertEquals(expected, TiffReader.details(path).getInfo(), path.toString());
    }

    public void markPages(Notebook notebook) throws IOException {
        List<Mark> marks = resources.jsonList("home/pages.json", Mark.class);
        for (int index = 0; index < marks.size(); index++) {
            if (index > 0) {
                notebook.appendWithSamePaper();
            }
            Mark mark = marks.get(index);
            notebook.getPage().setRGB(mark.getX(), mark.getY(), mark.getArgb());
        }
    }

    public void assertRejectedEditPreservesFile(Path path, NotebookInfo stale, NotebookInfo replacement) throws IOException {
        byte[] saved = Files.readAllBytes(path);
        assertThrows(IOException.class, () -> TiffInfoWriter.save(path, stale, replacement));
        assertArrayEquals(saved, Files.readAllBytes(path));
    }
}
