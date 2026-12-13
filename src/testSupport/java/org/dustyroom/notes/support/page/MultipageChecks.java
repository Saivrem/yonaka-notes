package org.dustyroom.notes.support.page;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.stream.ImageInputStream;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.StoredPage;

import static org.junit.jupiter.api.Assertions.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class MultipageChecks {
    public static void assertReleased(StoredPage original) {
        assertThrows(IOException.class, () -> {
            try (ImageInputStream input = original.open(0)) {
                input.read();
            }
        }, "All owners of the original TIFF generation released it");
    }

    public static void assertOnlyActiveSheetLoaded(Notebook book, int active) {
        assertEquals(active, book.currentIndex());
        assertSame(book.getPage(), book.cachedPage(active), "Visible ink " + active);
        for (int index = 0; index < book.pageCount(); index++) {
            if (index != active) {
                assertNull(book.cachedPage(index), "Inactive ink " + index);
                assertNull(book.cachedBackground(index), "Inactive paper " + index);
            }
        }
    }

    public static Path staged(Notebook book, int page, Path source) {
        Path path = book.storedPage(page).getFile();
        assertNotEquals(source, path);
        assertTrue(Files.exists(path));
        return path;
    }

    public static void assertAppended(PageFixture pages) {
        Notebook book = pages.getBook();
        assertOnlyActiveSheetLoaded(book, 3);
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
