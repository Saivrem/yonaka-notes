package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.io.Writer;

@FunctionalInterface
public interface FileContent {
    void write(Writer output) throws IOException;
}
