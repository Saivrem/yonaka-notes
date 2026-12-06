package org.dustyroom.notes.fe;

import org.junit.jupiter.api.Test;

class NotebookCloseHandlerTest {
    private final ExitProbe exit = new ExitProbe();

    @Test
    void macKeepsTheJvmAliveForOneSecondAfterWindowClosure() throws Exception {
        exit.schedule(true);
        exit.assertDelayedOnNonDaemonThread();
    }

    @Test
    void otherPlatformsExitOnTheNextSwingTurn() throws Exception {
        exit.schedule(false);
        exit.assertQueuedOnEdt();
    }
}
