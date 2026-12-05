package org.dustyroom.notes.fe;

import java.nio.file.Path;
import java.util.UUID;
import lombok.Value;

@Value
class NotebookDocument {
    Path path;
    UUID id;
}
