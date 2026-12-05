package org.dustyroom.notes.be.io;

import lombok.Value;
import org.dustyroom.notes.be.models.PrintResolution;

@Value
class TiffDirectory {
    long offset;
    long nextField;
    long next;
    long childrenField;
    String description;
    long width;
    long height;
    int density;
    long originalField;
    long original;
    PrintResolution resolution;
    String paperName;
}
