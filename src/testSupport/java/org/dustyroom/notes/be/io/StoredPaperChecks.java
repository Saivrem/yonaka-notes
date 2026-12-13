package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import javax.imageio.plugins.tiff.TIFFDirectory;
import javax.imageio.plugins.tiff.TIFFField;
import javax.imageio.stream.ImageInputStream;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.models.StoredPage;
import org.dustyroom.notes.support.page.MultipageChecks;
import org.dustyroom.notes.support.page.PageFixture;

import static javax.imageio.plugins.tiff.BaselineTIFFTagSet.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
final class StoredPaperChecks {
    private static final String DOCUMENT = "document";
    private final PageFixture pages;
    private final StoredPage source;
    private final List<String> originalTiles;

    static StoredPaperChecks saveOriginal(PageFixture pages) throws IOException {
        pages.saveAndReopen(DOCUMENT, false);
        StoredPage source = pages.getBook().storedBackground(0);
        return new StoredPaperChecks(pages, source, tiles(source));
    }

    void saveAndAssertReleased() throws IOException {
        pages.save(DOCUMENT, false);
        MultipageChecks.assertReleased(source);
    }

    void assertUndoRestoresImage() throws IOException {
        pages.undo();
        saveAndReopen();
        assertUnchanged(0);
    }

    void saveAndReopen() throws IOException {
        pages.saveAndReopen(DOCUMENT, false);
    }

    void assertUnchanged(int page) throws IOException {
        assertEquals(originalTiles, tiles(pages.getBook().storedBackground(page)), "JPEG tiles on sheet " + page);
        assertOriginal(page);
    }

    void assertAdjusted(int page) throws IOException {
        assertNotEquals(originalTiles, tiles(pages.getBook().storedBackground(page)), "JPEG tiles on sheet " + page);
        assertOriginal(page);
    }

    private void assertOriginal(int page) throws IOException {
        pages.assertImage("adjust/blue-12.png", pages.getBook().readOriginal(page));
    }

    private static List<String> tiles(StoredPage page) throws IOException {
        try (TiffSource source = new TiffSource(page);
             ImageInputStream stream = page.open(0)) {
            TIFFDirectory fields = source.metadata();
            assertEquals(COMPRESSION_JPEG, fields.getTIFFField(TAG_COMPRESSION).getAsInt(0));
            TIFFField starts = fields.getTIFFField(TAG_TILE_OFFSETS);
            TIFFField sizes = fields.getTIFFField(TAG_TILE_BYTE_COUNTS);
            List<String> tiles = new ArrayList<>();
            for (int i = 0; i < starts.getCount(); i++) {
                byte[] bytes = new byte[sizes.getAsInt(i)];
                stream.seek(starts.getAsLong(i));
                stream.readFully(bytes);
                tiles.add(HexFormat.of().formatHex(bytes));
            }
            return tiles;
        }
    }
}
