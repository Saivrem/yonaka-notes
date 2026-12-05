package org.dustyroom.notes.support.tiff;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.io.Worksheet;
import org.dustyroom.notes.support.FixtureFiles;

import static org.junit.jupiter.api.Assertions.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class WorksheetChecks {
    public static void assertSheets(String alphabet, List<Worksheet> sheets) throws IOException {
        List<String> expected = FixtureFiles.ROOT.jsonList("worksheets/" + alphabet + ".json", String.class);
        List<String> labels = sheets.stream()
                                   .map(Worksheet::getLabel)
                                   .toList();
        assertEquals(expected, labels, alphabet);
        for (Worksheet sheet : sheets) {
            BufferedImage page = sheet.read();
            String label = sheet.getLabel();
            assertEquals(960, page.getWidth(), label);
            assertEquals(1280, page.getHeight(), label);
            assertEquals(0, page.getRGB(0, 0), label);
            assertNotEquals(0, page.getRGB(60, 40), label);
        }
    }
}
