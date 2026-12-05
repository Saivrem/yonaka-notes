package org.dustyroom.notes.fe;

import java.awt.image.BufferedImage;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.support.editor.Edt;

import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
final class HistoryControls {
    private final CanvasFixture canvas;
    private int[] drawn;

    void captureGesture() {
        drawn = pixels();
        assertSame(canvas.edit().getItem(0).getAction(), canvas.historyButton(0).getAction());
        assertSame(canvas.edit().getItem(1).getAction(), canvas.historyButton(1).getAction());
    }

    void assertEmptyUndo() {
        assertArrayEquals(new int[drawn.length], pixels());
        assertFalse(canvas.edit().getItem(0).isEnabled());
        assertTrue(canvas.historyButton(1).isEnabled());
    }

    void assertRestored() {
        assertArrayEquals(drawn, pixels());
    }

    void assertErasedTap() {
        assertNotEquals(drawn[40 * 96 + 50], canvas.getPage().page().getRGB(50, 40));
    }

    private int[] pixels() {
        return CanvasFiles.region(canvas.getPage().page(), 96, 80);
    }

    static Notebook spilledClear() throws Exception {
        Notebook book = new Notebook(new BufferedImage(2816, 2816, BufferedImage.TYPE_INT_RGB));
        try {
            book.clearInk();
            assertTimeoutPreemptively(Duration.ofSeconds(10), () -> {
                while (book.replayActiveInk(false)) {
                    book.redo();
                    Thread.sleep(10);
                }
            });
            return book;
        } catch (Exception | Error failure) {
            book.close();
            throw failure;
        }
    }

    void undoThroughWorker(Notebook book) throws Exception {
        CountDownLatch ready = new CountDownLatch(1);
        Edt.run(() -> {
            canvas.open();
            canvas.getPage().showNotebook(book);
            canvas.getFiles().addPropertyChangeListener("enabled", event -> {
                if (canvas.getFiles().isEnabled()) {
                    ready.countDown();
                }
            });
            canvas.editUndo();
            assertFalse(canvas.getPage().isEnabled());
        });
        assertTrue(ready.await(10, TimeUnit.SECONDS), "Undo worker completed");
    }
}
