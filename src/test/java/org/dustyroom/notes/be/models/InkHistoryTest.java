package org.dustyroom.notes.be.models;

import java.awt.Point;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class InkHistoryTest {
    private final Point dot = new Point(5, 5);

    @Test
    void eachSheetKeepsItsBranchAcrossSaveAndEviction(@TempDir Path directory) throws Exception {
        try (Notebook notebook = Notebook.blank(48, 64)) {
            notebook.draw(dot, dot, 4);
            int ink = notebook.page().getRGB(5, 5);
            notebook.append();
            notebook.draw(dot, dot, 4);
            notebook.append();
            assertNull(notebook.cachedPage(0));
            NotebookDocuments.save(notebook, directory.resolve("three.tif"), true);
            assertFalse(notebook.canUndo());
            notebook.select(0);
            notebook.undo();
            assertEquals(0, notebook.page().getRGB(5, 5));
            assertTrue(notebook.isModified());
            notebook.redo();
            assertEquals(ink, notebook.page().getRGB(5, 5));
            assertFalse(notebook.isModified());
            notebook.undo();
            notebook.select(1);
            notebook.undo();
            notebook.draw(new Point(20, 20), new Point(25, 25), 4);
            assertFalse(notebook.canRedo());
            notebook.select(0);
            assertTrue(notebook.canRedo());
            notebook.redo();
            assertTrue(notebook.isModified());
        }
    }

    @Test
    void undoRestoresNativeGraySamplesAndKeepsPaperChanges() {
        BufferedImage gray = new BufferedImage(64, 64, BufferedImage.TYPE_USHORT_GRAY);
        gray.getRaster().setSample(5, 5, 0, 12345);
        try (Notebook notebook = new Notebook(gray)) {
            notebook.draw(dot, dot, 5);
            notebook.erase(dot, dot, 5);
            notebook.undo();
            assertEquals(65535, notebook.page().getRaster().getSample(5, 5, 1));
            notebook.undo();
            assertEquals(12345, notebook.page().getRaster().getSample(5, 5, 0));
            assertFalse(notebook.isModified());
            notebook.setPaper(0, Paper.DOTS);
            notebook.redo();
            notebook.undo();
            assertTrue(notebook.isModified());
        }
    }

    @Test
    void clearingAnOpaqueImportedPageRestoresExactSamplesWithUndo() {
        BufferedImage gray = new BufferedImage(37, 39, BufferedImage.TYPE_USHORT_GRAY);
        gray.getRaster().setSample(36, 38, 0, 12345);
        try (Notebook notebook = new Notebook(gray)) {
            notebook.clearInk();
            assertEquals(0, notebook.page().getRGB(36, 38) >>> 24);
            notebook.undo();
            assertEquals(12345, notebook.page().getRaster().getSample(36, 38, 0));
            assertFalse(notebook.isModified());
        }
    }

    @Test
    void oversizedClearPreservesPixelsAndRevision() {
        BufferedImage opaque = new BufferedImage(2100, 2100, BufferedImage.TYPE_INT_RGB);
        try (Notebook notebook = new Notebook(opaque)) {
            assertThrows(IllegalStateException.class, notebook::clearInk);
            assertSame(opaque, notebook.page());
            assertFalse(notebook.isModified());
            assertFalse(notebook.canUndo());
        }
    }

    @Test
    void trimmingKeepsRecentStepsAndDoesNotMistakeAnEvictedRevisionForTheSavePoint() {
        try (Notebook notebook = Notebook.blank(480, 640)) {
            Point end = new Point(850, 1170);
            for (int step = 0; step < 36; step++) {
                notebook.draw(dot, end, 4);
                notebook.erase(dot, end, 6);
                assertTrue(notebook.historyBytes() <= Notebook.HISTORY_LIMIT);
            }
            int retained = 0;
            while (notebook.canUndo()) {
                notebook.undo();
                retained++;
            }
            assertTrue(retained > 0 && retained < 72);
            assertTrue(notebook.isModified());
            for (int step = 0; step < retained; step++) {
                notebook.redo();
            }
            assertFalse(notebook.canRedo());
        }
    }

    @Test
    void erasingEmptyInkPreservesRedo() {
        try (Notebook notebook = Notebook.blank(32, 32)) {
            notebook.draw(dot, dot, 4);
            notebook.undo();
            notebook.erase(dot, dot, 4);
            assertFalse(notebook.canUndo());
            assertTrue(notebook.canRedo());
            assertFalse(notebook.isModified());
        }
    }
}
