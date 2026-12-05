package org.dustyroom.notes.fe;

import java.awt.GraphicsEnvironment;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assumptions.assumeFalse;

class TabletShutdownTest extends EditorTestBase {
    @Test
    void cancelledQuitKeepsListenerAndConfirmedQuitDetachesBeforeDisposal() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        TabletWindow window = resource(TabletWindow.class, () -> new TabletWindow(this));
        window.openWithInk();
        window.cancelQuit();
        window.assertListening();
        window.confirmQuit();
        window.assertDetachedBeforeDisposal();
    }
}
