package org.dustyroom.notes.be.services;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NotebookFactoryTest {
    @Test
    void createsAnIndependentWhitePageForEachNotebook() {
        BufferedImage first = NotebookFactory.createBlank().page();
        first.setRGB(4, 5, Color.BLUE.getRGB());

        BufferedImage second = NotebookFactory.createBlank().page();

        assertNotSame(first, second);
        assertEquals(480, second.getWidth());
        assertEquals(640, second.getHeight());
        int[] expected = new int[480 * 640];
        Arrays.fill(expected, Color.WHITE.getRGB());
        assertArrayEquals(expected, second.getRGB(0, 0, 480, 640, null, 0, 480));
        assertEquals(Color.BLUE.getRGB(), first.getRGB(4, 5));
    }
}
