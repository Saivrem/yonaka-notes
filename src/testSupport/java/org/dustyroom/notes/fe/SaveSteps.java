package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Point;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.Publication;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.SheetSize;
import org.dustyroom.notes.fe.i18n.UiText;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.editor.Edt;
import org.dustyroom.notes.support.languages.ShippedCatalogs;
import org.dustyroom.notes.support.notebook.RasterChecks;
import org.dustyroom.notes.support.persistence.DestinationFiles;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
final class SaveSteps {
    private final FileSession editor;
    private int[] snapshot;
    private int[] laterInk;
    private int publications;
    private Path failed;
    private UUID failedId;
    private Notebook current;
    private int[] currentInk;

    void chooseReservedDraft(String destination) throws Exception {
        if (!destination.equals("draft.tif")) {
            new DestinationFiles(editor.directory, "draft.tif", destination).prepare("file-link");
        }
        editor.chooseDestination(destination);
        editor.decision = SaveDecision.SAVE;
    }

    void assertReservedNameRejected() throws Exception {
        editor.assertErrorContains(I18n.text("draft.reserved"));
        assertTrue(Edt.call(() -> editor.files.getPendingPaths().isEmpty()));
        assertTrue(Files.notExists(editor.path("draft.tif")));
        assertNull(editor.replacementPrompt);
    }

    void declineReplacement(String fixture) throws Exception {
        editor.chooseDestination("existing.tif");
        ROOT.copy(fixture, editor.destination);
        editor.replaceExisting = false;
        Edt.run(() -> {
            current = editor.page.getNotebook();
            currentInk = RasterChecks.pixels(editor.page.page());
            editor.clickFile(3, "Save As…");
        });
    }

    void assertDeclinedReplacement(String fixture) throws Exception {
        Edt.run(() -> {
            assertEquals(editor.destination, editor.replacementPrompt);
            assertTrue(editor.files.getPendingPaths().isEmpty());
            assertNull(editor.error);
        });
        ROOT.assertBytes(fixture, editor.destination);
        assertCurrentInkUnchanged();
    }

    private void recover() {
        SaveFailures failures = EditorComponents.find(editor.root, SaveFailures.class);
        AbstractButton saveAs = EditorComponents.button(failures, I18n.text("file.saveAs"));
        assertTrue(saveAs.isVisible() && saveAs.isEnabled());
        assertEquals(failed.toString(), saveAs.getAccessibleContext().getAccessibleDescription());
        saveAs.doClick(0);
    }

    void cancelRecovery() throws Exception {
        failed = editor.destination;
        editor.chooseDestination(null);
        Edt.run(this::recover);
        assertTrue(Edt.call(() -> editor.files.saves.failed(failed)));
        editor.destination = failed;
    }

    void recoverFromHome() throws Exception {
        editor.chooseDestination("recovered.tif");
        editor.busy(this::recover);
        editor.awaitSaves();
        try (Notebook saved = TiffReader.open(editor.destination)) {
            assertEquals(Color.BLACK.getRGB(), saved.getPage().getRGB(20, 20));
        }
        Edt.run(() -> assertFalse(EditorComponents.find(editor.root, SaveFailures.class).isVisible()));
    }

    void failTwoSavesAndSwitchNotebook() throws Exception {
        editor.chooseDestination("absent/notes.tif");
        failed = editor.destination;
        editor.withWriterPaused(() -> {
            failedId = editor.page.getNotebook().getId();
            snapshot = RasterChecks.pixels(editor.page.page());
            editor.requestSave();
            editor.drawDot(12, 14);
            laterInk = RasterChecks.pixels(editor.page.page());
            assertFalse(Arrays.equals(snapshot, laterInk));
            editor.requestSave();
            editor.clickFile(0, "New Notebook");
        });
        awaitFailure();
        editor.chooseDestination("current.tif");
        editor.drawDot(8, 9);
    }

    void rejectRecoveryOverActiveNotebook(boolean duringDialog) throws Exception {
        CompletableFuture<Void> resume = duringDialog ? editor.pauseWriter() : null;
        try {
            if (duringDialog) {
                publishWhileChoosing(resume);
            } else {
                editor.save();
            }
            editor.drawDot(10, 11);
            Edt.run(() -> {
                current = editor.page.getNotebook();
                currentInk = RasterChecks.pixels(editor.page.page());
            });
            editor.busy(this::recover);
        } finally {
            if (resume != null) {
                resume.complete(null);
            }
        }
        editor.assertErrorContains(I18n.text("file.destinationOpen", editor.destination.getFileName()));
        assertTrue(Edt.call(() -> editor.files.saves.failed(failed)));
    }

    private void publishWhileChoosing(CompletableFuture<Void> resume) throws Exception {
        Edt.run(() -> {
            editor.requestSave();
            CompletableFuture<Void> saved = editor.files.saves.publication(editor.destination);
            editor.duringSaveDialog = () -> {
                resume.complete(null);
                Edt.await(saved);
            };
        });
    }

    void assertConflictIn(String catalog) throws Exception {
        String language = ShippedCatalogs.read(catalog).getId();
        Edt.run(() -> {
            String previous = I18n.language().getId();
            try {
                I18n.select(language);
                UiText.refresh();
                SaveFailures failures = EditorComponents.find(editor.root, SaveFailures.class);
                JLabel message = EditorComponents.find(failures, JLabel.class);
                String expected = I18n.text("file.failure", I18n.text("op.save"), editor.destination, I18n.text("file.changed"));
                assertEquals(expected, message.getText());
                assertEquals(expected, message.getToolTipText());
                assertTrue(EditorComponents.button(failures, I18n.text("file.retrySave")).isEnabled());
            } finally {
                I18n.select(previous);
                UiText.refresh();
            }
        });
    }

    void recoverBothVersions() throws Exception {
        List<NotebookDocument> writes = new ArrayList<>();
        Edt.run(() -> editor.files.addPropertyChangeListener("documentSaved",
                event -> writes.add((NotebookDocument) event.getNewValue())));
        editor.chooseDestination("recovered.tif");
        // Only replacement takes this monitor. Inspect the new file before the second save overwrites it.
        synchronized (Publication.class) {
            editor.busy(this::recover);
            FileSession.until("First recovered version published", () -> !writes.isEmpty());
            editor.assertSavedInk(snapshot);
        }
        editor.awaitSaves();
        try (Notebook saved = TiffReader.open(editor.destination)) {
            assertNotEquals(failedId, saved.getId());
            NotebookDocument expected = new NotebookDocument(editor.destination, saved.getId());
            assertEquals(List.of(expected, expected), writes);
            assertArrayEquals(laterInk, RasterChecks.pixels(saved.getPage()));
        }
        assertTrue(Files.notExists(failed));
        assertCurrentInkUnchanged();
    }

    private void assertCurrentInkUnchanged() throws Exception {
        Edt.run(() -> {
            assertSame(current, editor.page.getNotebook());
            assertTrue(current.isModified());
            assertArrayEquals(currentInk, RasterChecks.pixels(editor.page.page()));
        });
    }

    void openForSaving(String fixture) throws Exception {
        openForSaving(fixture, "notebook.tif");
    }

    private void openForSaving(String fixture, String filename) throws Exception {
        editor.chooseDestination(filename);
        ROOT.copy(fixture, editor.destination);
        editor.chooseSource(filename);
        editor.open();
        assertNull(editor.error);
    }

    void startWriting(int x, int y) throws Exception {
        editor.launch();
        openForSaving("tiff/blue-page.tif");
        Edt.run(() -> {
            editor.page.setSize(editor.page.getPreferredSize());
            editor.page.beginStroke(new Point(x, y), 1);
        });
    }

    void saveAndContinue(int x, int y, boolean releaseDuringSave) throws Exception {
        Point end = new Point(x, y);
        editor.saving(() -> {
            snapshot = RasterChecks.pixels(editor.page.page());
            editor.clickFile(2, "Save");
            assertTrue(editor.page.isEnabled());
            assertTrue(editor.page.gestureActive());
            editor.page.continueStroke(end, 1);
            if (releaseDuringSave) {
                editor.page.endStroke(end);
            }
        });
        Edt.run(() -> {
            if (!releaseDuringSave) {
                assertTrue(editor.page.gestureActive());
                editor.page.endStroke(end);
            }
            assertTrue(editor.page.getNotebook().isModified());
            laterInk = RasterChecks.pixels(editor.page.page());
            assertFalse(Arrays.equals(snapshot, laterInk));
        });
    }

    void assertFirstSave() throws Exception {
        editor.assertSavedInk(snapshot);
    }

    void undoAndRedoAcrossSave() throws Exception {
        Edt.run(() -> {
            Notebook book = editor.page.getNotebook();
            book.undo();
            assertFalse(book.isModified());
            assertArrayEquals(snapshot, RasterChecks.pixels(book.getPage()));
            book.redo();
            assertTrue(book.isModified());
        });
    }

    void saveLaterInk() throws Exception {
        editor.save();
        editor.assertSavedInk(laterInk);
        assertFalse(Edt.call(() -> editor.page.getNotebook().isModified()));
    }

    private void undoPendingClear() {
        snapshot = RasterChecks.pixels(editor.page.page());
        editor.page.clearInk();
        assertFalse(Arrays.equals(snapshot, RasterChecks.pixels(editor.page.page())));
        editor.requestSave();
        assertTrue(editor.files.getPendingPaths().contains(editor.destination));

        editor.page.undo.actionPerformed(null);
        assertArrayEquals(snapshot, RasterChecks.pixels(editor.page.page()));
    }

    void checkpointWhileClearIsPending() throws Exception {
        CompletableFuture<Void> resume = editor.pauseWriter();
        CompletableFuture<Void> checkpoint;
        try {
            Edt.run(this::undoPendingClear);
            checkpoint = Edt.call(editor.files.checkpoints::checkpoint);
        } finally {
            resume.complete(null);
        }
        checkpoint.get(10, TimeUnit.SECONDS);
        try (Notebook draft = TiffReader.open(editor.path("draft.tif"))) {
            assertArrayEquals(snapshot, RasterChecks.pixels(draft.getPage()));
        }
    }

    void undoPendingClearAndSaveOnQuit() throws Exception {
        editor.withWriterPaused(() -> {
            undoPendingClear();
            editor.decision = SaveDecision.SAVE;
            editor.files.requestQuit();
            assertEquals(1, editor.prompts);
        });
        editor.awaitQuit();
        editor.assertSavedInk(snapshot);
    }

    void choosePendingNameInSecondNotebook() throws Exception {
        editor.chooseDestination("notebook.tif");
        editor.withWriterPaused(() -> {
            snapshot = RasterChecks.pixels(editor.page.page());
            editor.requestSave();
            editor.clickFile(0, "New Notebook");
            editor.drawDot(8, 8);
            laterInk = RasterChecks.pixels(editor.page.page());
            assertFalse(Arrays.equals(snapshot, laterInk));
            editor.requestSave();
            editor.assertErrorContains(editor.destination.getFileName().toString());
        });
        editor.awaitSaves();
    }

    void assertOnlyFirstNotebookPublished() throws Exception {
        editor.assertSavedInk(snapshot);
        Edt.run(() -> {
            assertArrayEquals(laterInk, RasterChecks.pixels(editor.page.page()));
            assertTrue(editor.page.getNotebook().isModified());
        });
    }

    void occupyDestinationBeforePublication(String fixture) throws Exception {
        editor.chooseDestination("notebook.tif");
        CompletableFuture<Void> resume = editor.pauseWriter();
        try {
            Edt.run(editor::requestSave);
            editor.drawDot(8, 8);
            Edt.run(editor::requestSave);
            ROOT.copy(fixture, editor.destination);
        } finally {
            resume.complete(null);
        }
        awaitFailure();
        ROOT.assertBytes(fixture, editor.destination);
    }

    void retryOccupiedDestination() throws Exception {
        Edt.run(() -> editor.files.retrySave(editor.destination));
        awaitFailure();
    }

    void failReplacementAfterMovingFolder(String fixture) throws Exception {
        editor.launch();
        Files.createDirectory(editor.path("books"));
        openForSaving(fixture, "books/notebook.tif");
        editor.drawDot(3, 4);
        snapshot = Edt.call(() -> RasterChecks.pixels(editor.page.page()));
        Files.move(editor.destination.getParent(), editor.path("moved"));
        editor.save();
        awaitFailure();
    }

    void retryAfterReplacement(String fixture) throws Exception {
        Files.createDirectory(editor.destination.getParent());
        ROOT.copy(fixture, editor.destination);
        retryOccupiedDestination();
        editor.assertErrorContains(I18n.text("file.changed"));
        assertOccupiedFileUnchanged(fixture);
        Edt.run(() -> assertArrayEquals(snapshot, RasterChecks.pixels(editor.page.page())));
    }

    void retryAfterRestoringOriginal() throws Exception {
        Files.move(editor.path("moved"), editor.destination.getParent());
        retryAndCheckSnapshot();
    }

    void retryAfterMovingConflictingFile(String fixture) throws Exception {
        Path other = Files.move(editor.destination, editor.path("other.tif"));
        retryAndCheckSnapshot();
        ROOT.assertBytes(fixture, other);
    }

    private void retryAndCheckSnapshot() throws Exception {
        Edt.run(() -> editor.files.retrySave(editor.destination));
        editor.awaitSaves();
        editor.assertSavedInk(snapshot);
    }

    private void awaitFailure() throws Exception {
        FileSession.until("Save failed", () -> editor.files.saves.failed(editor.destination));
        editor.assertErrorContains(editor.destination.getFileName().toString());
    }

    void assertOccupiedFileUnchanged(String fixture) throws Exception {
        ROOT.assertBytes(fixture, editor.destination);
        assertTrue(Edt.call(() -> editor.page.getNotebook().isModified()));
    }

    void quitWithAnEditBeyondTheBudget() throws Exception {
        editor.chooseDestination("limited.tif");
        editor.drawDot(3, 4);
        editor.withWriterPaused(() -> {
            snapshot = RasterChecks.pixels(editor.page.page());
            editor.requestSave();
            editor.requestSave();
            assertNull(editor.error);
            editor.drawDot(8, 8);
            laterInk = RasterChecks.pixels(editor.page.page());
            assertFalse(Arrays.equals(snapshot, laterInk));
            editor.decision = SaveDecision.SAVE;
            editor.files.requestQuit();
            assertEquals(I18n.text("file.saveQueueFull"), editor.error);
            assertTrue(editor.files.isEnabled());
            assertEquals(1L, editor.quit.getCount());
        });
        editor.awaitSaves();
        assertFirstSave();
        Edt.run(() -> {
            assertTrue(editor.page.getNotebook().isModified());
            assertArrayEquals(laterInk, RasterChecks.pixels(editor.page.page()));
        });
    }

    void saveOversizedPage() throws Exception {
        editor.chooseDestination("oversized.tif");
        editor.busy(() -> editor.files.appendSizedPage(
                new SheetSize(editor.page.page().getWidth() + 1, editor.page.page().getHeight(), 96)));
        editor.drawDot(3, 4);
        Edt.run(() -> {
            assertEquals(1, editor.page.getNotebook().currentIndex());
            snapshot = RasterChecks.pixels(editor.page.page());
            editor.requestSave();
            assertEquals(I18n.text("file.savePageTooLarge"), editor.error);
            assertTrue(editor.files.getPendingPaths().isEmpty());
            assertTrue(editor.page.getNotebook().isModified());
        });
        assertTrue(Files.notExists(editor.destination));
    }

    void retryFromSmallerPage() throws Exception {
        editor.busy(() -> editor.files.selectPage(0));
        editor.save();
        try (Notebook saved = TiffReader.open(editor.destination)) {
            assertArrayEquals(snapshot, RasterChecks.pixels(saved.readPage(1)));
        }
    }

    void failFirstSave() throws Exception {
        editor.drawDot(3, 4);
        editor.chooseDestination("missing/failed.tif");
        editor.save();
        assertTrue(Edt.call(() -> editor.files.saves.failed(editor.destination)));
    }

    void tryAnotherNameWhileFailedSnapshotIsHeld() throws Exception {
        Path failed = editor.destination;
        editor.chooseDestination("retry.tif");
        Edt.run(editor::requestSave);
        assertEquals(I18n.text("file.saveQueueFull"), editor.error);
        Edt.run(() -> editor.files.discardFailedSave(failed));
        editor.awaitSaves();
    }

    void queueTwoPossibleDestinations(String first, String second) throws Exception {
        editor.launch();
        editor.drawDot(3, 4);
        editor.chooseDestination(first);
        editor.save();
        editor.assertErrorContains(editor.destination.getFileName().toString());
        int previousErrors = editor.errors;
        editor.chooseDestination(second);
        Edt.run(() -> editor.clickFile(3, "Save As…"));
        editor.awaitWriter();
        assertEquals(previousErrors, Edt.call(() -> editor.errors));
        assertSeparatePublications(editor.path(first), editor.destination);
    }

    private void assertSeparatePublications(Path first, Path second) throws Exception {
        Edt.run(() -> {
            NotebookSaves saves = editor.files.saves;
            List<String> pending = editor.files.getPendingPaths()
                                               .stream()
                                               .map(Path::toString)
                                               .toList();
            assertEquals(List.of(first.toString(), second.toString()), pending);
            CompletableFuture<Void> firstPublication = saves.publication(first);
            CompletableFuture<Void> secondPublication = saves.publication(second);
            assertNotSame(firstPublication, secondPublication);
            assertFalse(firstPublication.isDone());
            assertFalse(secondPublication.isDone());
        });
    }

    void failBothDestinations(String first, String second) throws Exception {
        DestinationFiles paths = new DestinationFiles(editor.directory, first, second);
        paths.prepare("existing-sensitive");
        // Both names must exist to prove they are distinct. Block replacement after approval.
        Files.createDirectory(paths.getTarget().resolveSibling(".yonaka-save.lock"));
        editor.launchWithInk();
        editor.chooseDestination(first);
        editor.save();
        awaitFailure();
        editor.chooseDestination(second);
        editor.saveAs();
        awaitFailure();
        assertSeparatePublications(paths.getTarget(), paths.getRequested());
        Edt.run(() -> {
            SaveFailures failures = EditorComponents.find(editor.root, SaveFailures.class);
            assertEquals(2, failures.getComponentCount());
            editor.files.discardFailedSave(paths.getTarget());
            assertEquals(1, failures.getComponentCount());
            String remaining = EditorComponents.button(failures, I18n.text("file.retrySave"))
                                               .getAccessibleContext().getAccessibleDescription();
            assertEquals(paths.getRequested().toString(), remaining);
        });
    }

    void discardFirstDestination(String first) throws Exception {
        Files.createDirectory(editor.destination.getParent());
        Edt.run(() -> editor.files.discardFailedSave(editor.path(first)));
        editor.awaitSaves();
        editor.assertSavedInk();
    }

    void repeatSaveThenEditAndSaveBeforeQuit() throws Exception {
        CompletableFuture<Void> firstOnDisk = new CompletableFuture<>();
        CompletableFuture<Void> allowSecond = new CompletableFuture<>();
        try {
            editor.withWriterPaused(() -> {
                editor.files.addPropertyChangeListener("documentSaved", event -> publications++);
                editor.page.endStroke(new Point(3, 4));
                snapshot = RasterChecks.pixels(editor.page.page());
                Notebook owner = editor.page.getNotebook();
                editor.requestSave();
                NotebookSave first = editor.files.saves.latest(owner);
                assertNotNull(first);
                editor.requestSave();
                assertSame(first, editor.files.saves.latest(owner));
                editor.files.saves.writer.execute(() -> {
                    firstOnDisk.complete(null);
                    allowSecond.join();
                });
                Point later = new Point(8, 8);
                editor.page.beginStroke(later, 1);
                editor.page.endStroke(later);
                laterInk = RasterChecks.pixels(editor.page.page());
                assertFalse(Arrays.equals(snapshot, laterInk));
                editor.requestSave();
                assertNotSame(first, editor.files.saves.latest(owner));
                assertTrue(editor.files.isEnabled());
                editor.files.requestQuit();
                assertFalse(editor.files.isEnabled());
                assertEquals(0, editor.prompts);
                assertEquals(1L, editor.quit.getCount());
            });
            firstOnDisk.get(10, TimeUnit.SECONDS);
            editor.assertSavedInk(snapshot);
        } finally {
            allowSecond.complete(null);
        }
        editor.awaitQuit();
        assertEquals(2, publications);
        editor.assertSavedInk(laterInk);
    }
}
