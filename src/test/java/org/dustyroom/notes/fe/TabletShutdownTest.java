package org.dustyroom.notes.fe;

import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

class TabletShutdownTest extends EditorTestBase {
    @Test
    void cancelledQuitKeepsListenerAndConfirmedQuitDetachesBeforeDisposal() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        CountDownLatch closed = new CountDownLatch(1);
        AtomicBoolean detached = new AtomicBoolean();
        AtomicReference<NotebookFiles.Decision> decision = new AtomicReference<>(NotebookFiles.Decision.CANCEL);
        SwingUtilities.invokeAndWait(() -> {
            JFrame frame = new JFrame();
            NotebookFiles files = installEditor(frame.getRootPane(), () -> null, () -> null,
                    message -> fail(message), decision::get, () -> {
                        detached.set(Arrays.stream(frame.getWindowListeners()).noneMatch(TabletInput.class::isInstance)
                                && Arrays.stream(frame.getWindowFocusListeners()).noneMatch(TabletInput.class::isInstance));
                        frame.dispose();
                        closed.countDown();
                    });
            PageCanvas canvas = EditorComponents.find(frame.getRootPane(), PageCanvas.class);
            Point point = new Point(1, 1);
            canvas.notebook().draw(point, point, 4);
            files.requestQuit();
            assertTrue(Arrays.stream(frame.getWindowListeners()).anyMatch(TabletInput.class::isInstance));
            assertEquals(1L, closed.getCount());
            decision.set(NotebookFiles.Decision.DISCARD);
            files.requestQuit();
        });
        assertTrue(closed.await(5, TimeUnit.SECONDS));
        assertTrue(detached.get());
    }
}
