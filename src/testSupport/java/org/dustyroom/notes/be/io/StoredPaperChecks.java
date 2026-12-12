package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import javax.imageio.plugins.tiff.TIFFDirectory;
import javax.imageio.plugins.tiff.TIFFField;
import javax.imageio.stream.FileImageInputStream;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static org.junit.jupiter.api.Assertions.assertEquals;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class StoredPaperChecks {
    static List<String> tiles(Path file) throws IOException {
        return tiles(file, 0);
    }

    static List<String> tiles(Path file, int page) throws IOException {
        long offset = TiffLayers.read(file).get(page).getBackground();
        try (TiffSource source = new TiffSource(file, offset);
             FileImageInputStream stream = new FileImageInputStream(file.toFile())) {
            TIFFDirectory fields = source.metadata();
            assertEquals(7, fields.getTIFFField(259).getAsInt(0));
            TIFFField starts = fields.getTIFFField(324);
            TIFFField sizes = fields.getTIFFField(325);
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
