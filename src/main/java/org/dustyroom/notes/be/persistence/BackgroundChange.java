package org.dustyroom.notes.be.persistence;

import java.io.IOException;

@FunctionalInterface
interface BackgroundChange {
    void run() throws IOException;
}
