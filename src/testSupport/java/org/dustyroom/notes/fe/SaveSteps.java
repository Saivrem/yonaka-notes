package org.dustyroom.notes.fe;

import java.awt.Point;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.support.editor.Edt;
import org.dustyroom.notes.support.notebook.RasterChecks;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
final class SaveSteps {
    private final FileSession editor;
    private int[] snapshot;
    private int[] laterInk;

    void startWriting(int x, int y) throws Exception {
        editor.chooseDestination("notebook.tif");
        ROOT.copy("tiff/blue-page.tif", editor.destination);
        editor.chooseSource("notebook.tif");
        editor.launch();
        editor.open();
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

    void saveTwoRevisionsAndQuit() throws Exception {
        CompletableFuture<Void> startWriter = new CompletableFuture<>();
        CompletableFuture<Void> firstOnDisk = new CompletableFuture<>();
        CompletableFuture<Void> allowSecond = new CompletableFuture<>();
        try {
            Edt.run(() -> {
                editor.files.saves.writer.execute(startWriter::join);
                editor.page.endStroke(new Point(3, 4));
                snapshot = RasterChecks.pixels(editor.page.page());
                editor.files.requestSave();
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
                assertTrue(editor.files.isEnabled());
                editor.files.requestQuit();
                assertFalse(editor.files.isEnabled());
                assertEquals(0, editor.prompts);
                assertEquals(1L, editor.quit.getCount());
            });
            startWriter.complete(null);
            firstOnDisk.get(10, TimeUnit.SECONDS);
            assertSavedInk(snapshot);
        } finally {
            startWriter.complete(null);
            allowSecond.complete(null);
        }
        editor.awaitQuit();
        assertSavedInk(laterInk);
    }

    private void assertSavedInk(int[] expected) throws Exception {
        try (Notebook saved = TiffReader.open(editor.destination)) {
            assertArrayEquals(expected, RasterChecks.pixels(saved.getPage()));
        }
    }
}
