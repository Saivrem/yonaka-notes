package org.dustyroom.notes.fe;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JComponent;
import javax.swing.RepaintManager;
import org.dustyroom.notes.support.editor.Edt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class CanvasRepaint extends RepaintManager implements AutoCloseable {
    private final PageCanvas canvas;
    private final RepaintManager previous;
    private final CountDownLatch requested = new CountDownLatch(1);

    CanvasRepaint(PageCanvas canvas) {
        this.canvas = canvas;
        previous = currentManager(canvas);
        setCurrentManager(this);
    }

    @Override
    public void addDirtyRegion(JComponent component, int x, int y, int width, int height) {
        previous.addDirtyRegion(component, x, y, width, height);
        if (component == canvas && x == 0 && y == 0 && width >= canvas.getWidth() && height >= canvas.getHeight()) {
            requested.countDown();
        }
    }

    void await() throws InterruptedException {
        assertTrue(requested.await(10, TimeUnit.SECONDS), "Full repaint after the last resize");
    }

    void assertRequested() {
        assertEquals(0, requested.getCount(), "Full repaint requested while painting the restored size");
    }

    @Override
    public void close() throws Exception {
        Edt.run(() -> setCurrentManager(previous));
    }
}
