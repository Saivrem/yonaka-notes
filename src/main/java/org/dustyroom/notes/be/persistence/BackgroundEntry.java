package org.dustyroom.notes.be.persistence;

import java.nio.file.Path;
import lombok.Value;

@Value
public class BackgroundEntry {
    Path file;
    String title;
    String description;

    @Override
    public String toString() {
        return title;
    }
}
