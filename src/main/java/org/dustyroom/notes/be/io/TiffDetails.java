package org.dustyroom.notes.be.io;

import lombok.Value;
import org.dustyroom.notes.be.models.NotebookInfo;

@Value
public class TiffDetails {
    NotebookInfo info;
    int pages;
}
