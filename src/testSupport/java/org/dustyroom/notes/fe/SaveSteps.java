package org.dustyroom.notes.fe;

import java.awt.Point;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.SheetSize;
import org.dustyroom.notes.support.editor.Edt;
import org.dustyroom.notes.support.notebook.RasterChecks;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
final class SaveSteps {
    private final FileSession editor;
    private int[] snapshot;
    private int[] laterInk;
    private int publications;

    void openForSaving(String fixture) throws Exception {
        editor.chooseDestination("notebook.tif");
        ROOT.copy(fixture, editor.destination);
        editor.chooseSource("notebook.tif");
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
        assertSavedInk(snapshot);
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
        assertSavedInk(laterInk);
        assertFalse(Edt.call(() -> editor.page.getNotebook().isModified()));
    }

    private void undoPendingClear() {
        snapshot = RasterChecks.pixels(editor.page.page());
        editor.page.clearInk();
        assertFalse(Arrays.equals(snapshot, RasterChecks.pixels(editor.page.page())));
        editor.files.requestSave();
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
        assertSavedInk(snapshot);
    }

    void choosePendingNameInSecondNotebook() throws Exception {
        editor.chooseDestination("notebook.tif");
        editor.withWriterPaused(() -> {
            snapshot = RasterChecks.pixels(editor.page.page());
            editor.files.requestSave();
            editor.clickFile(0, "New Notebook");
            editor.drawDot(8, 8);
            laterInk = RasterChecks.pixels(editor.page.page());
            assertFalse(Arrays.equals(snapshot, laterInk));
            editor.files.requestSave();
            editor.assertErrorContains(editor.destination.getFileName().toString());
        });
        editor.awaitSaves();
    }

    void assertOnlyFirstNotebookPublished() throws Exception {
        assertSavedInk(snapshot);
        Edt.run(() -> {
            assertArrayEquals(laterInk, RasterChecks.pixels(editor.page.page()));
            assertTrue(editor.page.getNotebook().isModified());
        });
    }

    void occupyDestinationBeforePublication(String fixture) throws Exception {
        editor.chooseDestination("notebook.tif");
        CompletableFuture<Void> resume = editor.pauseWriter();
        try {
            Edt.run(editor.files::requestSave);
            editor.drawDot(8, 8);
            Edt.run(editor.files::requestSave);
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
            editor.files.requestSave();
            editor.files.requestSave();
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
            editor.files.requestSave();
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
        Edt.run(editor.files::requestSave);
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
        Edt.run(() -> editor.files.getItem(3).doClick(0));
        editor.files.saves.writer.submit(() -> { }).get(10, TimeUnit.SECONDS);
        assertEquals(previousErrors, Edt.call(() -> editor.errors));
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
                editor.files.requestSave();
                NotebookSave first = editor.files.saves.latest(owner);
                assertNotNull(first);
                editor.files.requestSave();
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
                editor.files.requestSave();
                assertNotSame(first, editor.files.saves.latest(owner));
                assertTrue(editor.files.isEnabled());
                editor.files.requestQuit();
                assertFalse(editor.files.isEnabled());
                assertEquals(0, editor.prompts);
                assertEquals(1L, editor.quit.getCount());
            });
            firstOnDisk.get(10, TimeUnit.SECONDS);
            assertSavedInk(snapshot);
        } finally {
            allowSecond.complete(null);
        }
        editor.awaitQuit();
        assertEquals(2, publications);
        assertSavedInk(laterInk);
    }

    private void assertSavedInk(int[] expected) throws Exception {
        try (Notebook saved = TiffReader.open(editor.destination)) {
            assertArrayEquals(expected, RasterChecks.pixels(saved.getPage()));
        }
    }
}
