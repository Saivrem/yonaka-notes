package org.dustyroom.notes.be.io;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class WorksheetTest {
    @Test
    void allBundledSheetsHaveTransparentPaperAndTheOriginalGrid() throws Exception {
        assertEquals(10, Worksheet.HIRAGANA.size());
        assertEquals(10, Worksheet.KATAKANA.size());
        for (Worksheet sheet : Stream.concat(Worksheet.HIRAGANA.stream(), Worksheet.KATAKANA.stream()).toList()) {
            BufferedImage image = sheet.read();
            assertEquals(960, image.getWidth());
            assertEquals(1280, image.getHeight());
            assertEquals(0, image.getRGB(0, 0));
            assertNotEquals(0, image.getRGB(60, 40));
        }
    }

    @Test
    void savedKanaSheetKeepsItsNameAndTransparentOriginal(@TempDir Path directory) throws Exception {
        Path file = directory.resolve("practice.tif");
        Worksheet sheet = Worksheet.KATAKANA.getLast();
        BufferedImage original = sheet.read();
        try (Notebook notebook = Notebook.blank(480, 640)) {
            notebook.fitImagePaper(original, sheet.getLabel());
            NotebookDocuments.save(notebook, file, true);
        }
        try (Notebook notebook = TiffReader.open(file)) {
            assertEquals("ワヲン", notebook.paperName(0));
            BufferedImage restored = notebook.readOriginal(0);
            int width = original.getWidth();
            int height = original.getHeight();
            assertArrayEquals(original.getRGB(0, 0, width, height, null, 0, width),
                    restored.getRGB(0, 0, width, height, null, 0, width));
        }
    }

    @Test
    void exportedTemplateReplacesDestinationWithExactBundledPng(@TempDir Path directory) throws Exception {
        Path target = directory.resolve("lesson.png");
        Files.writeString(target, "previous content");
        Worksheet.KANJI.export(target);
        try (InputStream input = Worksheet.class.getResourceAsStream("/worksheets/Kanji-template.png")) {
            assertArrayEquals(input.readAllBytes(), Files.readAllBytes(target));
        }
        assertEquals(0, Worksheet.KANJI.read().getRGB(80, 60));
    }
}
