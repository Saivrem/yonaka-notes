package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Point;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.attribute.FileTime;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.persistence.NotebookDraft;
import org.dustyroom.notes.be.persistence.RecentNotebook;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.support.editor.Edt;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
final class DraftSteps {
    private final FileSession editor;
    private Path obstacle;
    private Path book;
    private RecentNotebooks index;

    void launch() throws Exception {
        editor.chooseDestination("saved.tif");
        editor.launch();
        Edt.run(() -> editor.startDraft(new NotebookDraft(editor.directory)));
        FileSession.until("idle after restoring draft", editor.files::isEnabled);
    }

    private Path draft() {
        return editor.path("draft.tif");
    }

    void assertDraft(boolean present) {
        assertEquals(present, Files.exists(draft()));
    }

    void checkpointInk() throws Exception {
        editor.drawDot(3, 4);
        FileSession.until("draft checkpoint", () -> Files.isRegularFile(draft()));
    }

    void navigateWithoutCheckpoint() throws Exception {
        FileTime written = Files.getLastModifiedTime(draft());
        editor.busy(() -> editor.files.selectPage(1));
        // Span the debounce interval. A submitted write atomically replaces this tiny fixture.
        Thread.sleep(2000);
        assertEquals(written, Files.getLastModifiedTime(draft()));
    }

    void cancelHome() throws Exception {
        Edt.run(() -> editor.files.goHome(() -> fail("Cancel left the editor")));
    }

    void discardAtHome() throws Exception {
        CountDownLatch home = new CountDownLatch(1);
        Edt.run(() -> editor.files.goHome(home::countDown));
        assertTrue(home.await(5, TimeUnit.SECONDS));
    }

    void prepareDraft(String source) throws Exception {
        try (NotebookDraft storage = new NotebookDraft(editor.directory);
             Notebook notebook = TiffReader.open(ROOT.copy(source, editor.path("source.tif")))) {
            storage.write(notebook, null);
        }
    }

    void prepareTwoPages() throws Exception {
        try (NotebookDraft storage = new NotebookDraft(editor.directory); Notebook notebook = Notebook.blank(40, 40)) {
            notebook.append();
            notebook.draw(new Point(5, 5), new Point(7, 7), 3);
            storage.write(notebook, null);
        }
    }

    UUID restoreAndCheckpoint() throws Exception {
        try (NotebookDraft storage = new NotebookDraft(editor.directory); Notebook restored = storage.restore()) {
            UUID expected = restored.getId();
            restored.draw(new Point(16, 16), new Point(18, 18), 4);
            storage.write(restored, null);
            try (NotebookDraft other = new NotebookDraft(editor.directory)) {
                assertThrows(IOException.class, other::restore);
            }
            restored.select(1);
            assertEquals(Color.BLACK.getRGB(), restored.getPage().getRGB(6, 6));
            return expected;
        }
    }

    void assertSavedCheckpoint(UUID expected) throws Exception {
        try (Notebook saved = TiffReader.open(editor.destination)) {
            assertEquals(expected, saved.getId());
            assertEquals(2, saved.pageCount());
            assertEquals(Color.BLACK.getRGB(), saved.getPage().getRGB(17, 17));
        }
    }

    void blockCleanup() throws IOException {
        Files.delete(draft());
        Files.createDirectory(draft());
        obstacle = Files.createFile(draft().resolve("prevent-delete"));
    }

    void allowCleanup() throws IOException {
        Files.delete(obstacle);
        editor.error = null;
    }

    void saveAndCheckOpenedDestination() throws Exception {
        CountDownLatch opened = new CountDownLatch(1);
        Edt.run(() -> editor.files.addPropertyChangeListener("documentOpened", event -> {
            if (editor.destination.equals(((NotebookDocument) event.getNewValue()).getPath())) {
                opened.countDown();
            }
        }));
        editor.save();
        assertEquals(0L, opened.getCount());
        try (Notebook saved = TiffReader.open(editor.destination)) {
            assertEquals(1, saved.pageCount());
        }
    }

    void installScannedFolder() throws Exception {
        Path folder = Files.createDirectory(editor.path("books"));
        Path nested = Files.createDirectory(folder.resolve("nested"));
        book = ROOT.copy("home/red-ink.tif", folder.resolve("one.TIFF"));
        Files.copy(book, nested.resolve("two.tif"));
        ROOT.copy("home/damaged.tif", folder.resolve("damaged.tif"));

        index = new RecentNotebooks(editor.path("home.db"));
    }

    void rememberScannedNotebook() throws Exception {
        RecentNotebook discovered = index.entries(book.getParent()).getFirst();
        index.remember(book, discovered.getId(), true);
    }

    void assertScans(String expectation) throws Exception {
        for (Map.Entry<String, List<String>> entry : ROOT.jsonListMap("editor/drafts/" + expectation + ".json", String.class).entrySet()) {
            List<String> actual = index.entries(editor.path(entry.getKey()))
                    .stream()
                    .map(RecentNotebook::getPath)
                    .map(editor.directory::relativize)
                    .map(path -> path.toString().replace('\\', '/'))
                    .toList();
            assertEquals(entry.getValue(), actual, entry.getKey());
        }
    }

    Path linuxDocuments(String fixture) throws IOException {
        Path config = editor.path("user-dirs.dirs");
        if (fixture != null) {
            try (BufferedReader input = ROOT.reader("editor/drafts/" + fixture)) {
                String template = input.readLine();
                Files.writeString(config, template.replace("{profile}", editor.directory.toString()));
            }
        }
        return NotebookFolder.linuxDocuments(editor.directory, config);
    }
}
