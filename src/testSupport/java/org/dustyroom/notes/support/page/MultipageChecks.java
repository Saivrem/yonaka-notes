package org.dustyroom.notes.support.page;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.models.Notebook;

import static org.junit.jupiter.api.Assertions.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class MultipageChecks {
    public static Path staged(Notebook book, int page, Path source) {
        Path path = book.storedPage(page).getFile();
        assertNotEquals(source, path);
        assertTrue(Files.exists(path));
        return path;
    }

    public static void assertAppended(PageFixture pages) {
        Notebook book = pages.getBook();
        assertEquals(3, book.currentIndex());
        assertEquals(62, book.getPage().getWidth());
        assertEquals(42, book.getPage().getHeight());
        pages.assertPixel("clear");
    }

    public static void assertSavedOrder(PageFixture pages) throws IOException {
        Notebook book = pages.getBook();
        assertEquals(4, book.pageCount());
        for (int index = 0; index < 3; index++) {
            BufferedImage expected = PageFixture.PAGES.image("multipage/page-" + index + ".png");
            BufferedImage actual = book.readPage(index);
            assertEquals(expected.getWidth(), actual.getWidth());
            assertEquals(expected.getHeight(), actual.getHeight());
            assertEquals(expected.getRGB(0, 0), actual.getRGB(0, 0));
        }
        book.select(1);
        pages.assertPixel("marked");
        assertEquals(1, book.density(1));
        assertEquals(2, book.density(3));
    }
}
