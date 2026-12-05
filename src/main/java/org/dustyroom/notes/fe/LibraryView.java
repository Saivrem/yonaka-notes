package org.dustyroom.notes.fe;

import java.nio.file.Path;
import java.util.List;
import lombok.Value;
import org.dustyroom.notes.be.persistence.BackgroundEntry;

@Value
class LibraryView {
    List<BackgroundEntry> items;
    Path preferred;
}
