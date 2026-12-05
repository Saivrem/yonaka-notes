package org.dustyroom.notes.support.home;

import java.nio.file.Path;
import java.util.UUID;
import lombok.Value;

@Value
public class Copies {
    Path original;
    Path copy;
    UUID id;
}
