package org.dustyroom.notes.support.page;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.PrintResolution;
import org.dustyroom.notes.be.models.SheetSize;
import org.dustyroom.notes.support.notebook.RasterChecks;

import static org.junit.jupiter.api.Assertions.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class DeletedPages {
    public static void assertOrder(PageFixture pages, int first, int second) throws IOException {
        try (Notebook saved = TiffReader.open(pages.file("without"));
             Notebook source = TiffReader.open(pages.file("source"))) {
            assertEquals(2, saved.pageCount());
            RasterChecks.assertPixels(source.readPage(first), saved.readPage(0), "first remaining page");
            RasterChecks.assertPixels(source.readPage(second), saved.readPage(1), "second remaining page");
        }
    }

    public static void assertRestoredAt(PageFixture pages, int index) throws IOException {
        Notebook book = pages.getBook();
        MultipageChecks.assertOnlyActiveSheetLoaded(book, index);
        assertEquals(3, book.pageCount());
        assertTrue(book.isModified());
        try (Notebook source = TiffReader.open(pages.file("source"))) {
            RasterChecks.assertPixels(source.readPage(index), book.getPage(), "restored page " + index);
        }
    }

    public static void insertImageSheet(PageFixture pages) throws IOException {
        Notebook book = pages.getBook();
        book.append(SheetSize.millimetres(25.4, 50.8, 72));
        pages.fitImage("delete/guide.png");
        book.append();
    }

    public static void assertRestoredImage(PageFixture pages, int[] rendered) throws IOException {
        Notebook book = pages.getBook();
        assertEquals(1, book.currentIndex());
        assertEquals(3, book.pageCount());
        pages.assertPixel("black");
        assertEquals(PrintResolution.dpi(72), book.resolution(1));
        assertEquals(Paper.IMAGE, book.paper(1));
        assertEquals(pages.placement("shifted"), book.placement(1));
        pages.assertImage("delete/guide.png", book.readOriginal(1));
        BufferedImage background = book.readBackground(1);
        assertEquals(72, background.getWidth());
        assertEquals(144, background.getHeight());
        assertArrayEquals(rendered, RasterChecks.pixels(background));
    }

    public static void awaitReleased(Path file) {
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            while (Files.exists(file)) {
                Thread.sleep(10);
            }
        });
    }
}
