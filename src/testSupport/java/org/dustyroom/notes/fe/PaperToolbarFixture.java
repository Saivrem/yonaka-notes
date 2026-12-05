package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.support.editor.Edt;

import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
final class PaperToolbarFixture {
    private final CanvasFixture canvas;

    void change(Paper previous, Paper preset) throws Exception {
        if (previous != Paper.PLAIN) {
            select(previous);
        }
        select(preset);
    }

    private void select(Paper preset) throws Exception {
        CountDownLatch changed = new CountDownLatch(1);
        Edt.run(() -> {
            PageCanvas page = canvas.getPage();
            page.addPropertyChangeListener("page", event -> changed.countDown());
            canvas.click(preset.toString());
        });
        assertTrue(changed.await(5, TimeUnit.SECONDS), preset.name());
        assertEquals(preset, canvas.getPage().getNotebook().paper(0));
    }

    private BufferedImage display() {
        PageCanvas page = canvas.getPage();
        page.dispatchEvent(new MouseEvent(page, MouseEvent.MOUSE_EXITED, 0, 0, -1, -1, 0, false));
        return CanvasFixture.painted(page);
    }

    int assertPattern(boolean center, boolean vertical, boolean horizontal) {
        BufferedImage before = display();
        int white = Color.WHITE.getRGB();
        assertEquals(List.of(center, vertical, horizontal), List.of(before.getRGB(24, 24) == white,
                before.getRGB(24, 13) == white, before.getRGB(13, 24) == white));
        return before.getRGB(24, 24);
    }

    void assertDrawn() {
        canvas.assertPixels("drawn", display());
    }

    void assertErased(int originalPaper) {
        canvas.assertInk("erased");
        assertEquals(originalPaper, display().getRGB(24, 24));
    }

    void prepareStrip(String tool, int width) {
        canvas.width().setValue(width);
        Graphics2D ink = canvas.getPage().page().createGraphics();
        try {
            ink.setColor("Eraser".equals(tool) ? Color.BLACK : Color.WHITE);
            ink.fillRect(0, 0, 480, 128);
        } finally {
            ink.dispose();
        }
        canvas.click(tool);
    }

    void assertTaper(String tool, double tip, double middle, double full, double tolerance) {
        assertEquals(tip, markedHeight(40, tool), tolerance, "tip");
        assertEquals(middle, markedHeight(120, tool), tolerance, "middle");
        assertEquals(full, markedHeight(200, tool), tolerance, "full pressure");
    }

    private double markedHeight(int x, String tool) {
        double height = 0;
        for (int y = 0; y < 128; y++) {
            int pixel = canvas.getPage().page().getRGB(2 * x, y);
            height += 1 - ("Eraser".equals(tool) ? pixel >>> 24 : pixel & 255) / 255.0;
        }
        return height / 2;
    }
}
