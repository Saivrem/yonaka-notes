package org.dustyroom.notes.fe;

import java.awt.Color;

import java.nio.file.Path;
import javax.swing.*;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ClearPageTest extends EditorTestBase {
    @Test
    void clearsOnlyCurrentInkAndRoundTripsWithPaper(@TempDir Path directory) throws Exception {
        JRootPane root = new JRootPane();
        SwingUtilities.invokeAndWait(() -> {
            installEditor(root);
            PageCanvas page = EditorComponents.find(root, PageCanvas.class);
            Notebook book = page.getNotebook();
            AbstractButton clear = EditorComponents.button(root, "Clear page ink");
            clear.doClick();
            assertFalse(book.isModified());
            book.getPage().setRGB(30, 30, Color.RED.getRGB());
            assertDoesNotThrow(() -> book.append());
            assertDoesNotThrow(() -> book.setPaper(1, Paper.GRID));
            book.getPage().setRGB(500, 800, Color.BLUE.getRGB());
            clear.doClick();
            assertEquals(0, book.getPage().getRGB(500, 800));
            page.undo.actionPerformed(null);
            assertEquals(Color.BLUE.getRGB(), book.getPage().getRGB(500, 800));
            page.redo.actionPerformed(null);
            assertEquals(0, book.getPage().getRGB(500, 800));
        });
        Path path = directory.resolve("cleared.tif");
        NotebookDocuments.save(EditorComponents.find(root, PageCanvas.class).getNotebook(), path, true);
        try (Notebook reopened = TiffReader.open(path)) {
            assertEquals(Color.RED.getRGB(), reopened.getPage().getRGB(30, 30));
            assertEquals(Paper.GRID, reopened.paper(1));
            reopened.select(1);
            assertEquals(0, reopened.getPage().getRGB(500, 800));
        }
    }
}
