package org.dustyroom.notes.be.io;

import java.awt.image.BufferedImage;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Path;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.support.notebook.RasterChecks;
import org.dustyroom.notes.support.tiff.TiffTestBase;
import org.dustyroom.notes.support.tiff.WorksheetChecks;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WorksheetTest extends TiffTestBase {
    @Test
    void allBundledSheetsHaveTransparentPaperAndTheOriginalGrid() throws Exception {
        WorksheetChecks.assertSheets("Hiragana", Worksheet.HIRAGANA);
        WorksheetChecks.assertSheets("Katakana", Worksheet.KATAKANA);
    }

    @Test
    void savedKanaSheetKeepsItsNameAndTransparentOriginal() throws Exception {
        Worksheet sheet = Worksheet.KATAKANA.getLast();
        BufferedImage original = sheet.read();
        Notebook book = createNotebook(480, 640);
        book.fitImagePaper(original, sheet.getLabel());

        Notebook reopened = saveAndReopen(book, workspace.resolve("practice.tif"), true);
        assertEquals("ワヲン", reopened.paperName(0));
        RasterChecks.assertPixels(original, reopened.readOriginal(0), sheet.getFilename());
    }

    @Test
    void newExportKeepsAnOccupiedNameIntact() throws Exception {
        Path target = resources.copy("tiff/first-page.png", workspace.resolve("lesson.png"));
        assertThrows(FileAlreadyExistsException.class, () -> Worksheet.KANJI.export(target, Publication.CREATE));
        resources.assertBytes("tiff/first-page.png", target);
    }

    @Test
    void exportedTemplateReplacesDestinationWithExactBundledPng() throws Exception {
        Path target = resources.copy("tiff/first-page.png", workspace.resolve("lesson.png"));
        Worksheet.KANJI.export(target);
        resources.assertBytes("worksheets/Kanji-template.png", target);
        assertEquals(0, Worksheet.KANJI.read().getRGB(80, 60));
    }
}
