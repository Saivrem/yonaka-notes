package org.dustyroom.notes.be.services;

import java.awt.Color;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NotebookFactoryTest {
    @Test
    void createsAnIndependentTransparentPageForEachNotebook() {
        BufferedImage first = NotebookFactory.createBlank().getPage();
        first.setRGB(4, 5, Color.BLUE.getRGB());

        BufferedImage second = NotebookFactory.createBlank().getPage();

        assertNotSame(first, second);
        assertEquals(960, second.getWidth());
        assertEquals(1280, second.getHeight());
        int[] expected = new int[960 * 1280];
        assertArrayEquals(expected, second.getRGB(0, 0, 960, 1280, null, 0, 960));
        assertEquals(Color.BLUE.getRGB(), first.getRGB(4, 5));
    }
}
