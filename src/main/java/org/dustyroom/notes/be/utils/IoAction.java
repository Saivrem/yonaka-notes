package org.dustyroom.notes.be.utils;

import java.io.IOException;

@FunctionalInterface
public interface IoAction {
    IoAction NONE = () -> {};

    void run() throws IOException;
}
