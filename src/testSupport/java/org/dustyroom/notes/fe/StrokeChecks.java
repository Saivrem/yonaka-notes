package org.dustyroom.notes.fe;

import java.awt.image.BufferedImage;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static org.junit.jupiter.api.Assertions.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class StrokeChecks {
    static void assertSymmetricCaps(BufferedImage ink) {
        assertEquals(ink.getRGB(1, 2), ink.getRGB(20, 2));
        assertTrue((ink.getRGB(20, 2) & 255) < 64);
    }

    static void assertRoundTap(BufferedImage ink) {
        assertEquals(255 * (1 - Math.PI / 4), ink.getRGB(5, 6) & 255, 10);
    }

    static void assertHalfCoveredEdges(BufferedImage ink) {
        assertEquals(128, ink.getRGB(40, 18) >>> 24, 1);
        assertEquals(128, ink.getRGB(40, 22) >>> 24, 1);
    }

    static double erasedWidth(BufferedImage ink, int x) {
        double erased = 0;
        for (int y = 0; y < ink.getHeight(); y++) {
            erased += 1 - (ink.getRGB(x, y) >>> 24) / 255.0;
        }
        return erased;
    }
}
