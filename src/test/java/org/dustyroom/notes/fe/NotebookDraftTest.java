package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.io.TiffWriter;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.persistence.NotebookDraft;
import org.dustyroom.notes.be.persistence.RecentNotebook;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class NotebookDraftTest extends EditorTestBase {
    @TempDir Path directory;
    private NotebookFiles files;
    private PageCanvas page;
    private String error;
    private int prompts;
    private int saveDialogs;
    private SaveDecision decision = SaveDecision.CANCEL;
    private final CountDownLatch quit = new CountDownLatch(1);

    private static <T> T edt(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    private void awaitIdle() throws Exception {
        for (int i = 0; i < 500; i++) {
            if (edt(files::isEnabled)) {
                return;
            }
            Thread.sleep(20);
        }
        fail("File operation did not finish");
    }

    private void install() throws Exception {
        edt(() -> {
            JRootPane root = new JRootPane();
            files = installEditor(root, () -> null, () -> {
                saveDialogs++;
                return directory.resolve("saved.tif");
            },
                    message -> error = message, () -> {
                        prompts++;
                        return decision;
                    }, quit::countDown);
            page = EditorComponents.find(root, PageCanvas.class);
            page.setSize(page.getPreferredSize());
            files.startDraft(new NotebookDraft(directory));
            return null;
        });
        awaitIdle();
    }

    @Test
    void checkpointQuitRestoreAndDiscardThroughEditor() throws Exception {
        install();
        Path draft = directory.resolve("draft.tif");
        assertFalse(Files.exists(draft));
        edt(() -> {
            for (int type : List.of(MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED)) {
                page.dispatchEvent(new MouseEvent(page, type, 0, 0, 3, 4, 1, false, MouseEvent.BUTTON1));
            }
            return null;
        });
        for (int i = 0; i < 500 && !Files.exists(draft); i++) {
            Thread.sleep(20);
        }
        assertTrue(Files.exists(draft));
        SwingUtilities.invokeAndWait(files::requestQuit);
        assertTrue(quit.await(10, TimeUnit.SECONDS));
        assertEquals(0, prompts);
        install();
        assertEquals(Color.BLACK.getRGB(), edt(() -> page.page().getRGB(6, 8)));
        SwingUtilities.invokeAndWait(() -> files.goHome(() -> fail("Cancel left the editor")));
        assertTrue(Files.exists(draft));
        decision = SaveDecision.DISCARD;
        SwingUtilities.invokeAndWait(() -> files.open(directory.resolve("missing.tif")));
        awaitIdle();
        assertNotNull(error);
        assertTrue(Files.exists(draft));
        CountDownLatch home = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> files.goHome(home::countDown));
        assertTrue(home.await(5, TimeUnit.SECONDS));
        assertFalse(Files.exists(draft));
        assertEquals(3, prompts);
    }

    @Test
    void restoredPagesSurviveNewCheckpointsAndFirstSave() throws Exception {
        try (NotebookDraft initial = new NotebookDraft(directory); Notebook book = Notebook.blank(40, 40)) {
            book.append();
            book.draw(new Point(5, 5), new Point(7, 7), 3);
            initial.write(book, null);
        }
        UUID expected;
        try (NotebookDraft storage = new NotebookDraft(directory); Notebook restored = storage.restore()) {
            expected = restored.getId();
            restored.draw(new Point(16, 16), new Point(18, 18), 4);
            storage.write(restored, null);
            try (NotebookDraft other = new NotebookDraft(directory)) {
                assertThrows(IOException.class, other::restore);
            }
            restored.select(1);
            assertEquals(Color.BLACK.getRGB(), restored.getPage().getRGB(6, 6));
        }
        install();
        SwingUtilities.invokeAndWait(() -> files.getItem(2).doClick(0));
        awaitIdle();
        assertNull(error);
        assertFalse(Files.exists(directory.resolve("draft.tif")));
        try (Notebook saved = TiffReader.open(directory.resolve("saved.tif"))) {
            assertEquals(expected, saved.getId());
            assertEquals(2, saved.pageCount());
            assertEquals(Color.BLACK.getRGB(), saved.getPage().getRGB(17, 17));
        }
    }

    @Test
    void successfulSaveKeepsDestinationWhenDraftCleanupFails() throws Exception {
        try (NotebookDraft storage = new NotebookDraft(directory); Notebook book = Notebook.blank(20, 20)) {
            storage.write(book, null);
        }
        install();
        Path draft = directory.resolve("draft.tif");
        Files.delete(draft);
        Files.createDirectory(draft);
        Path obstacle = Files.createFile(draft.resolve("prevent-delete"));

        CountDownLatch opened = new CountDownLatch(1);
        Path target = directory.resolve("saved.tif");
        SwingUtilities.invokeAndWait(() -> {
            files.addPropertyChangeListener("documentOpened", event -> {
                if (target.equals(((NotebookDocument) event.getNewValue()).getPath())) {
                    opened.countDown();
                }
            });
            files.getItem(2).doClick(0);
        });
        awaitIdle();
        assertEquals(0L, opened.getCount());
        assertNotNull(error);
        try (Notebook saved = TiffReader.open(target)) {
            assertEquals(1, saved.pageCount());
        }
        Files.delete(obstacle);
        error = null;
        SwingUtilities.invokeAndWait(() -> files.getItem(2).doClick(0));
        awaitIdle();
        assertNull(error);
        assertEquals(1, saveDialogs);
        assertFalse(Files.exists(draft));
    }

    @Test
    void scansOnlyTopLevelReadableTiffsAndKeepsOpenedPaths() throws Exception {
        Path folder = Files.createDirectory(directory.resolve("books"));
        Path nested = Files.createDirectory(folder.resolve("nested"));
        Path book = folder.resolve("one.TIFF");
        RecentNotebooks store = new RecentNotebooks(directory.resolve("home.db"));
        try (Notebook notebook = Notebook.blank(10, 10)) {
            TiffWriter.save(notebook, book);
            Files.copy(book, nested.resolve("two.tif"));
            Files.writeString(folder.resolve("damaged.tif"), "invalid");
            assertEquals(List.of(book), store.entries(folder).stream().map(RecentNotebook::getPath).toList());
            assertTrue(store.entries(directory).isEmpty());
            store.remember(book, notebook.getId(), true);
            assertEquals(1, store.entries(folder).size());
            assertEquals(book, store.entries(directory).getFirst().getPath());
        }
    }

    @Test
    void resolvesLocalizedAndRedirectedLinuxDocuments() throws Exception {
        Path config = directory.resolve("user-dirs.dirs");
        assertEquals(directory.resolve("Documents"), NotebookFolder.linuxDocuments(directory, config));
        Files.writeString(config, "XDG_DOCUMENTS_DIR=\"$HOME/Мои документы\"");
        assertEquals(directory.resolve("Мои документы"), NotebookFolder.linuxDocuments(directory, config));
        Path redirected = directory.resolve("redirected");
        Files.writeString(config, "XDG_DOCUMENTS_DIR=\"" + redirected + "\"");
        assertEquals(redirected, NotebookFolder.linuxDocuments(directory, config));
    }
}
