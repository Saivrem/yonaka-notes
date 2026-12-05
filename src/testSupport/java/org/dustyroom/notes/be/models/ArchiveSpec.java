package org.dustyroom.notes.be.models;

import java.util.List;
import lombok.Value;

@Value
class ArchiveSpec {
    int width;
    int height;
    int band;
    int value;
    List<int[]> points;
}
