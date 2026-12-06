package org.dustyroom.notes.fe;

import java.awt.Point;
import java.util.Arrays;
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
    private Point end;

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
        end = new Point(x, y);
        editor.busy(() -> {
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

    private void assertSavedInk(int[] expected) throws Exception {
        try (Notebook saved = TiffReader.open(editor.destination)) {
            assertArrayEquals(expected, RasterChecks.pixels(saved.getPage()));
        }
    }
}
