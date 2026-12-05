package org.dustyroom.notes.fe;

import java.awt.Point;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JFrame;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.editor.Edt;

import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
final class TabletWindow implements AutoCloseable {
    private final EditorTestBase base;
    private final CountDownLatch closed = new CountDownLatch(1);
    private JFrame frame;
    private NotebookFiles files;
    private SaveDecision decision = SaveDecision.CANCEL;
    private boolean detached;

    void openWithInk() throws Exception {
        Edt.run(() -> {
            frame = new JFrame();
            files = base.installEditor(frame.getRootPane(), () -> null, () -> null, message -> fail(message),
                    () -> decision, this::disposeAfterQuit);
            PageCanvas page = EditorComponents.find(frame.getRootPane(), PageCanvas.class);
            Point dot = new Point(1, 1);
            page.getNotebook().draw(dot, dot, 4);
        });
    }

    void cancelQuit() throws Exception {
        Edt.run(files::requestQuit);
    }

    void assertListening() throws Exception {
        Edt.run(() -> assertTrue(Arrays.stream(frame.getWindowListeners()).anyMatch(TabletInput.class::isInstance)));
        assertEquals(1L, closed.getCount());
    }

    private void disposeAfterQuit() {
        detached = Arrays.stream(frame.getWindowListeners()).noneMatch(TabletInput.class::isInstance)
                && Arrays.stream(frame.getWindowFocusListeners()).noneMatch(TabletInput.class::isInstance);
        frame.dispose();
        closed.countDown();
    }

    void confirmQuit() throws Exception {
        decision = SaveDecision.DISCARD;
        Edt.run(files::requestQuit);
        assertTrue(closed.await(5, TimeUnit.SECONDS));
    }

    void assertDetachedBeforeDisposal() {
        assertTrue(detached);
    }

    @Override
    public void close() throws Exception {
        if (files != null && closed.getCount() > 0) {
            confirmQuit();
        }
    }
}
