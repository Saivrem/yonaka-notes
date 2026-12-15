package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Point;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.attribute.FileTime;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.AbstractButton;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.persistence.NotebookDraft;
import org.dustyroom.notes.be.persistence.RecentNotebook;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.editor.Edt;
import org.dustyroom.notes.support.notebook.RasterChecks;
import org.dustyroom.notes.support.persistence.DestinationFiles;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.function.Executable;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
final class DraftSteps {
    private final FileSession editor;
    private Path obstacle;
    private Path book;
    private RecentNotebooks index;
    private CompletableFuture<Void> resumeWriter;
    private CompletableFuture<Void> firstPublication;
    private Notebook secondNotebook;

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
        assertDraft(false);
        minuteElapsed();
        assertDraft(true);
    }

    private void minuteElapsed() throws Exception {
        Edt.call(editor.files.checkpoints::checkpoint).get(10, TimeUnit.SECONDS);
    }

    void checkpointWhileReopenWaitsForRetry(String replacement) throws Exception {
        Path original = Files.move(editor.destination, editor.path("original.tif"));
        // A byte-identical copy can preserve every attribute exposed by the Windows provider.
        ROOT.copy(replacement, editor.destination);
        editor.drawDot(3, 4);
        editor.withWriterPaused(() -> {
            editor.requestSave();
            editor.clickFile(1, "Open…");
        });
        FileSession.until("Conflicting save failed", () -> editor.files.saves.failed(editor.destination));
        editor.assertErrorContains(I18n.text("file.changed"));
        ROOT.assertBytes(replacement, editor.destination);
        minuteElapsed();
        assertDraft(true);
        Files.move(editor.destination, editor.path("conflict.tif"));
        Files.move(original, editor.destination);
    }

    void retryAndVerifyReopenedInk() throws Exception {
        Notebook previous = Edt.call(editor.page::getNotebook);
        int[] expected = Edt.call(() -> RasterChecks.pixels(previous.getPage()));
        Edt.run(this::clickRetry);
        FileSession.until("Reopen finished after retry",
                () -> editor.files.isEnabled() && editor.page.getNotebook() != previous);
        Edt.run(() -> {
            assertFalse(editor.page.getNotebook().isModified());
            assertArrayEquals(expected, RasterChecks.pixels(editor.page.page()));
        });
        editor.awaitWriter();
        assertDraft(false);
    }

    void startNextNotebook() throws Exception {
        Edt.run(() -> editor.clickFile(0, "New Notebook"));
        editor.assertInk(0, false);
    }

    void checkpointUndoDuringTwoSaves() throws Exception {
        editor.drawDot(3, 4);
        editor.withWriterPaused(() -> {
            editor.requestSave();
            editor.drawDot(8, 8);
            editor.requestSave();
            editor.page.undo.actionPerformed(null);
            assertFalse(editor.files.checkpoints.checkpoint().isDone());
        });
        editor.awaitSaves();
        editor.awaitWriter();
    }

    void assertDraftMatchesEditor() throws Exception {
        int[] expected = Edt.call(() -> RasterChecks.pixels(editor.page.page()));
        assertTrue(Edt.call(() -> editor.page.getNotebook().isModified()));
        try (Notebook recovered = TiffReader.open(draft());
             Notebook saved = TiffReader.open(editor.destination)) {
            assertArrayEquals(expected, RasterChecks.pixels(recovered.getPage()));
            assertFalse(Arrays.equals(expected, RasterChecks.pixels(saved.getPage())));
        }
    }

    void navigateWithoutCheckpoint() throws Exception {
        FileTime written = Files.getLastModifiedTime(draft());
        editor.busy(() -> editor.files.selectPage(1));
        minuteElapsed();
        assertEquals(written, Files.getLastModifiedTime(draft()));
    }

    void checkpointLastPageMovedToFront() throws Exception {
        assertDraft(false);
        Edt.run(() -> editor.files.movePage(editor.page.getNotebook().pageCount() - 1, 0));
        minuteElapsed();
        assertDraft(true);
    }

    void assertRecoveryOrder(String name) throws IOException {
        List<String> pages = ROOT.jsonList("editor/drafts/" + name + ".json", String.class);
        try (Notebook recovered = TiffReader.open(draft())) {
            RasterChecks.assertPages(ROOT, pages, recovered);
        }
    }

    void cancelHome() throws Exception {
        Edt.run(() -> editor.files.goHome(() -> fail("Cancel left the editor")));
    }

    void discardAtHome() throws Exception {
        CountDownLatch home = new CountDownLatch(1);
        Edt.run(() -> editor.files.goHome(home::countDown));
        assertTrue(home.await(5, TimeUnit.SECONDS));
    }

    private static void writeCheckpoint(NotebookDraft storage, Notebook notebook) throws IOException {
        try (Notebook snapshot = notebook.snapshot()) {
            storage.writeSnapshot(notebook, snapshot);
        }
    }

    void prepareDraft(String source) throws Exception {
        try (NotebookDraft storage = new NotebookDraft(editor.directory);
             Notebook notebook = TiffReader.open(ROOT.copy(source, editor.path("source.tif")))) {
            writeCheckpoint(storage, notebook);
        }
    }

    void replaceDraftAfterFirstSave(String secondFile) throws IOException {
        try (NotebookDraft storage = new NotebookDraft(editor.directory);
             Notebook first = storage.restore();
             Notebook second = TiffReader.open(ROOT.copy(secondFile, editor.path("second.tif")))) {
            second.setId(first.getId());
            storage.discard(first);
            writeCheckpoint(storage, second);
            storage.discard(first);
        }
    }

    void attemptCheckpointWhileFirstOwnsDraft(String secondFile) throws IOException {
        try (NotebookDraft storage = new NotebookDraft(editor.directory);
             Notebook first = storage.restore();
             Notebook second = TiffReader.open(ROOT.copy(secondFile, editor.path("second.tif")))) {
            assertTrue(storage.owns(first));
            assertThrows(IOException.class, () -> writeCheckpoint(storage, second));
        }
    }

    void assertRecoveryInk(String fixture) throws IOException {
        try (NotebookDraft storage = new NotebookDraft(editor.directory);
             Notebook recovered = storage.restore();
             Notebook expected = TiffReader.open(ROOT.copy(fixture, editor.path("expected.tif")))) {
            RasterChecks.assertPixels(expected.getPage(), recovered.getPage(), fixture);
        }
    }

    void queueCheckpointsAcrossDocumentSwitch(String firstFile, String secondFile) throws Exception {
        try (NotebookDraft storage = new NotebookDraft(editor.directory);
             Notebook first = TiffReader.open(ROOT.copy(firstFile, editor.path("first.tif")));
             Notebook second = TiffReader.open(ROOT.copy(secondFile, editor.path("second.tif")))) {
            Deque<Runnable> writer = new ArrayDeque<>();
            AtomicReference<Notebook> current = new AtomicReference<>(first);
            NotebookCheckpoints checkpoints = new NotebookCheckpoints(storage, writer::addLast, Runnable::run,
                    current::get, Notebook::isModified, () -> true, Assertions::fail);
            Edt.run(() -> {
                first.applyPaper(Paper.GRID);
                checkpoints.changed();
                checkpoints.checkpoint();
                writer.addLast(() -> assertDraft(false));
                current.set(second);
                second.applyPaper(Paper.GRID);
                checkpoints.changed();
                checkpoints.checkpoint();
            });
            while (!writer.isEmpty()) {
                writer.removeFirst().run();
            }
        }
    }

    void retrySaveAfterPaperCheckpoint(Paper paper) throws Exception {
        try (NotebookDraft storage = new NotebookDraft(editor.directory);
             Notebook document = storage.restore()) {
            Deque<Runnable> writer = new ArrayDeque<>();
            NotebookCheckpoints checkpoints = new NotebookCheckpoints(storage, writer::addLast, Runnable::run,
                    () -> document, Notebook::isModified, () -> true, Assertions::fail);
            long originalSave = Edt.call(checkpoints::checkpointMark);
            Edt.run(() -> {
                document.applyPaper(paper);
                checkpoints.changed();
                checkpoints.checkpoint();
            });
            writer.removeFirst().run();
            checkpoints.discardSaved(document, originalSave);
        }
    }

    void assertRecoveryPaper(Paper expected) throws IOException {
        try (NotebookDraft storage = new NotebookDraft(editor.directory);
             Notebook recovered = storage.restore()) {
            assertNotNull(recovered);
            assertEquals(expected, recovered.paper(0));
        }
    }

    void rejectUnpublishedReservedPath(String filename, String layout, String alias) throws IOException {
        DestinationFiles paths = new DestinationFiles(editor.directory, "profile/" + filename, alias + "/" + filename);
        paths.prepare(layout);
        try (NotebookDraft draft = new NotebookDraft(paths.getTarget().getParent())) {
            assertTrue(Files.notExists(paths.getTarget()));
            assertThrows(IOException.class, () -> draft.checkDocumentPath(paths.getRequested()));
        }
    }

    void requestFirstNotebookWhileEditingSecond() throws Exception {
        launch();
        requestFirstNotebookWhileEditingSecond(false);
    }

    private void requestFirstNotebookWhileEditingSecond(boolean checkpoint) throws Exception {
        editor.save();
        editor.drawDot(3, 4);
        resumeWriter = editor.pauseWriter();
        try {
            Edt.run(() -> {
                editor.requestSave();
                firstPublication = editor.files.saves.publication(editor.destination);
                editor.clickFile(0, "New Notebook");
                secondNotebook = editor.page.getNotebook();
                if (checkpoint) {
                    editor.drawDot(3, 4);
                    assertFalse(editor.files.checkpoints.checkpoint().isDone());
                    editor.decision = SaveDecision.DISCARD;
                }
                editor.files.open(editor.destination);
            });
            FileSession.until("Reopen is waiting for its file", () -> firstPublication.getNumberOfDependents() > 0);
        } catch (Exception | Error failure) {
            resumeWriter.complete(null);
            throw failure;
        }
    }

    void writeInSecondNotebookBeforeFirstPublication() throws Exception {
        try {
            editor.drawDot(3, 4);
        } finally {
            resumeWriter.complete(null);
        }
        firstPublication.get(10, TimeUnit.SECONDS);
        // The writer publishes on the EDT and queues the continuation of the waiting Open.
        editor.awaitSaves();
    }

    void assertSecondNotebookStillAcceptsInput() throws Exception {
        Edt.run(() -> {
            assertTrue(editor.files.isEnabled(), "A late Open started replacing the edited notebook");
            assertSame(secondNotebook, editor.page.getNotebook());
        });
        editor.assertInk(Color.BLACK.getRGB(), true);
    }

    void leaveWhileReopenWaitsForSave(HomePanelSteps home, boolean goHome) throws Exception {
        home.launch();
        home.openNewNotebook();
        Edt.run(editor::attachPage);
        editor.chooseDestination("saved.tif");
        requestFirstNotebookWhileEditingSecond(true);
        // Let the first Save finish, but hold the second notebook's draft until its queued Open has run.
        CompletableFuture<Void> resumeDiscard = editor.pauseWriter();
        AtomicReference<Path> opening = new AtomicReference<>();
        try {
            Edt.run(() -> {
                editor.files.addPropertyChangeListener("documentOpening", event -> opening.set((Path) event.getNewValue()));
                if (goHome) {
                    home.tryReturnHome();
                } else {
                    editor.clickFile(0, "New Notebook");
                }
                assertFalse(editor.files.isEnabled());
            });
            resumeWriter.complete(null);
            editor.awaitSaves();
            Edt.run(() -> assertNull(opening.get(), "Stale Open started during draft discard"));
        } finally {
            resumeWriter.complete(null);
            resumeDiscard.complete(null);
        }
        FileSession.until("Draft discarded", editor.files::isEnabled);
        assertDraft(false);
        if (goHome) {
            Edt.run(() -> assertTrue(EditorComponents.find(editor.root, HomePanel.class).isVisible()));
            home.openNewNotebook();
        }
        editor.assertInk(0, false);
    }

    void assertNewInkRestoredAfterQuit() throws Exception {
        editor.drawDot(3, 4);
        UUID id = Edt.call(() -> editor.page.getNotebook().getId());
        Edt.run(editor.files::requestQuit);
        editor.awaitQuit();
        launch();
        assertEquals(id, Edt.call(() -> editor.page.getNotebook().getId()));
        editor.assertInk(Color.BLACK.getRGB(), false);
    }

    void cancelNewWhileReopenWaitsForSave() throws Exception {
        launch();
        requestFirstNotebookWhileEditingSecond(true);
        try {
            editor.decision = SaveDecision.CANCEL;
            Edt.run(() -> {
                editor.clickFile(0, "New Notebook");
                assertSame(secondNotebook, editor.page.getNotebook());
            });
        } finally {
            resumeWriter.complete(null);
        }
        FileSession.until("Requested notebook reopened",
                () -> editor.files.isEnabled() && editor.page.getNotebook() != secondNotebook);
        UUID expected = TiffReader.details(editor.destination).getInfo().getId();
        assertEquals(expected, Edt.call(() -> editor.page.getNotebook().getId()));
        editor.assertInk(Color.BLACK.getRGB(), false);
    }

    void prepareTwoPages() throws Exception {
        try (NotebookDraft storage = new NotebookDraft(editor.directory); Notebook notebook = Notebook.blank(40, 40)) {
            notebook.append();
            notebook.draw(new Point(5, 5), new Point(7, 7), 3);
            writeCheckpoint(storage, notebook);
        }
    }

    UUID restoreAndCheckpoint() throws Exception {
        try (NotebookDraft storage = new NotebookDraft(editor.directory); Notebook restored = storage.restore()) {
            UUID expected = restored.getId();
            restored.draw(new Point(16, 16), new Point(18, 18), 4);
            writeCheckpoint(storage, restored);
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

    void discardFailedSaveAndQuitImmediately() throws Exception {
        editor.withWriterPaused(() -> {
            editor.files.discardFailedSave(editor.destination);
            editor.files.requestQuit();
        });
        editor.awaitQuit();
        assertTrue(Files.notExists(editor.destination));
        assertDraft(true);
    }

    private int[] leaveAfterReturningToPendingSave(boolean redo, Runnable leave) throws Exception {
        editor.drawDot(3, 4);
        int[] expected = Edt.call(() -> RasterChecks.pixels(editor.page.page()));
        editor.withWriterPaused(() -> {
            editor.requestSave();
            if (redo) {
                editor.page.undo.actionPerformed(null);
            } else {
                editor.drawDot(8, 8);
            }
            assertFalse(Arrays.equals(expected, RasterChecks.pixels(editor.page.page())));
            assertFalse(editor.files.checkpoints.checkpoint().isDone());

            if (redo) {
                editor.page.redo.actionPerformed(null);
            } else {
                editor.page.undo.actionPerformed(null);
            }
            assertArrayEquals(expected, RasterChecks.pixels(editor.page.page()));
            leave.run();
        });
        assertEquals(0, editor.prompts);
        return expected;
    }

    void quitAfterReturningToPendingSave(boolean redo) throws Exception {
        int[] expected = leaveAfterReturningToPendingSave(redo, editor.files::requestQuit);
        editor.awaitQuit();
        editor.assertSavedInk(expected);
        assertDraft(false);
    }

    void leaveBeforeSaveFails() throws Exception {
        editor.chooseDestination("missing/failed.tif");
        leaveAfterReturningToPendingSave(false, () -> editor.clickFile(0, "New Notebook"));
        editor.awaitWriter();
        assertTrue(Edt.call(() -> editor.files.saves.failed(editor.destination)));
        editor.assertInk(0, false);
    }

    void retryPreviousNotebookSave() throws Exception {
        Files.createDirectory(editor.destination.getParent());
        Edt.run(() -> editor.files.retrySave(editor.destination));
        editor.awaitSaves();
    }

    void quitWithFailedSave() throws Exception {
        Edt.run(editor.files::requestQuit);
        FileSession.until("Failed Save restored the editor after recovery", editor.files::isEnabled);
        assertEquals(1L, editor.quit.getCount());
        assertDraft(true);
    }

    void discardWhileRetryingDraft() throws Exception {
        Files.delete(draft());
        editor.drawDot(8, 8);
        editor.decision = SaveDecision.DISCARD;
        editor.withWriterPaused(() -> {
            editor.files.retrySave(draft());
            editor.clickFile(0, "New Notebook");
        });
        editor.awaitWriter();
        FileSession.until("New notebook ready after discarding recovery", editor.files::isEnabled);
        editor.assertInk(0, false);
        assertDraft(false);
    }

    void quitDuringRetryWithBlockedDraft() throws Exception {
        editor.drawDot(8, 8);
        int failures = editor.errors;
        editor.withWriterPaused(() -> {
            editor.files.retrySave(draft());
            editor.files.requestQuit();
        });
        FileSession.until("Final draft failed again", () -> editor.files.isEnabled() && editor.errors > failures);
        assertEquals(1L, editor.quit.getCount());
        editor.assertInk(Color.BLACK.getRGB(), true);
    }

    void retryPreviousSaveDuringFinalDraft() throws Exception {
        Files.createDirectory(draft());
        editor.drawDot(8, 8);
        retryDuringQuit(editor::requestSave, () -> {
            editor.clickFile(0, "New Notebook");
            editor.drawDot(3, 4);
        }, this::clickRetry);
        FileSession.until("The new draft still needs recovery", () -> editor.files.isEnabled()
                && failureButton("file.retrySave") != null);
        editor.assertErrorContains(draft().getFileName().toString());
        assertEquals(1L, editor.quit.getCount());
        editor.assertInk(Color.BLACK.getRGB(), true);
    }

    void retrySaveAsDuringDiscard() throws Exception {
        editor.drawDot(3, 4);
        editor.decision = SaveDecision.DISCARD;
        retryDuringQuit(() -> editor.clickFile(3, "Save As…"), () -> {
            editor.drawDot(8, 8);
            assertFalse(editor.files.checkpoints.checkpoint().isDone());
        }, () -> {
            editor.drawDot(18, 18);
            clickRetry();
        });
        Edt.run(() -> {
            assertTrue(editor.files.isEnabled());
            assertEquals(1, editor.prompts);
            assertTrue(editor.page.getNotebook().isModified());
            assertEquals(Color.BLACK.getRGB(), editor.page.page().getRGB(36, 36));
        });
    }

    private void retryDuringQuit(Runnable save, Executable beforeQuit, Executable afterRestore) throws Exception {
        editor.chooseDestination("missing/failed.tif");
        try {
            Edt.run(() -> {
                save.run();
                resumeWriter = editor.pauseWriter();
                beforeQuit.execute();
                editor.files.requestQuit();
            });
            FileSession.until("Failed Save restored the editor before the draft finished",
                    () -> editor.files.isEnabled() && editor.files.saves.failed(editor.destination));
            Files.createDirectory(editor.destination.getParent());
            Edt.run(afterRestore);
        } finally {
            if (resumeWriter != null) {
                resumeWriter.complete(null);
            }
        }
        editor.awaitSaves();
    }

    private void clickRetry() {
        failureButton("file.retrySave").doClick(0);
    }

    void saveAndVerifyLatestInk() throws Exception {
        int[] expected = Edt.call(() -> RasterChecks.pixels(editor.page.page()));
        editor.save();
        editor.assertSavedInk(expected);
    }

    void saveInsteadOfRetryingDraft() throws Exception {
        Files.delete(draft());
        AbstractButton retry = Edt.call(() -> failureButton("file.retrySave"));
        editor.withWriterPaused(() -> {
            editor.requestSave();
            retry.doClick(0);
        });
        editor.awaitSaves();
        Edt.run(() -> {
            assertNull(failureButton("file.retrySave"));
            assertNull(failureButton("file.discardPending"));
            retry.doClick(0);
        });
        editor.awaitWriter();
    }

    void failFinalDraft() throws Exception {
        editor.drawDot(3, 4);
        Files.createDirectory(draft());
        Edt.run(editor.files::requestQuit);
        FileSession.until("Final draft offers a retry", () -> editor.files.isEnabled() && editor.error != null);
        assertEquals(1L, editor.quit.getCount());
        editor.assertInk(Color.BLACK.getRGB(), true);
    }

    void retryWhileAppendingPage() throws Exception {
        Files.delete(draft());
        editor.busy(() -> {
            editor.files.appendPage();
            AbstractButton retry = failureButton("file.retrySave");
            assertFalse(retry.isEnabled());
            assertFalse(failureButton("file.discardPending").isEnabled());
            retry.doClick(0);
            editor.files.retrySave(draft());
            editor.files.discardFailedSave(draft());
        });
        Edt.run(() -> {
            assertEquals(2, editor.page.getNotebook().pageCount());
            assertTrue(failureButton("file.discardPending").isEnabled());
            AbstractButton retry = failureButton("file.retrySave");
            assertTrue(retry.isEnabled());
            retry.doClick(0);
        });
        editor.awaitWriter();
        assertTrue(Edt.call(editor.files::isEnabled));
        assertEquals(1L, editor.quit.getCount());
        try (Notebook saved = TiffReader.open(draft())) {
            assertEquals(2, saved.pageCount());
            assertEquals(Color.BLACK.getRGB(), saved.getPage().getRGB(6, 8));
        }
    }

    private AbstractButton failureButton(String key) {
        return EditorComponents.button(editor.root, I18n.text(key));
    }

    void retryFinalDraft() throws Exception {
        Files.delete(draft());
        Edt.run(() -> editor.files.retrySave(draft()));
        editor.awaitQuit();
        try (Notebook saved = TiffReader.open(draft())) {
            assertEquals(Color.BLACK.getRGB(), saved.getPage().getRGB(6, 8));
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
