package org.dustyroom.notes.be.io;

import java.awt.Point;
import java.nio.file.Path;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.be.services.NotebookFactory;
import org.dustyroom.notes.support.tiff.PaperFiles;
import org.dustyroom.notes.support.tiff.TiffTestBase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NotebookPaperTest extends TiffTestBase {
    @Test
    void erasingOnImportedSixteenBitGrayPreservesOtherSamples() throws Exception {
        Path file = install("tiff/gray-page.tif");
        Notebook book = openNotebook(file);
        Point erased = new Point(5, 5);
        book.erase(erased, erased, 3);
        TiffWriter.save(book, file);
        closeNotebook(book);

        assertInk("tiff/erased-gray.json", openNotebook(file));
    }

    @Test
    void paperOnlyChangesNeedSavingAndSurviveEviction() throws Exception {
        Notebook book = own(NotebookFactory.createBlank());
        Path file = workspace.resolve("notebook.tif");
        NotebookDocuments.save(book, file, false);
        assertFalse(book.isModified());
        book.applyPaper(Paper.DOTS);
        assertTrue(book.isModified());
        book.append();
        book.append();
        NotebookDocuments.save(book, file, false);
        book.select(0);
        book.setPaper(0, Paper.GRID);
        assertTrue(book.isModified());
        book.select(2);

        PaperFiles.assertGuideSurvivesEviction(saveAndReopen(book, file, false));
    }

    @Test
    void renameHashImportThenSaveAsKeepsIndependentPaperAndPortableInk() throws Exception {
        PaperFiles files = paperFiles();
        try (Notebook book = files.importAndRename("tiff/blue-page.tif")) {
            files.assertImported(book, "tiff/blue-page.tif");
            files.markGridPage(book);
            files.saveOriginal(book);
            files.assertFailedSaveAsKeepsIdentity(book);
            files.saveCopy(book);
        }
        files.eraseAndAppendInPortableCopies();
        files.assertBothReadableInStandardViewer();
    }
}
