package org.dustyroom.notes.fe.settings;

import java.io.IOException;

@FunctionalInterface
interface FileAction {
    void run() throws IOException;
}
