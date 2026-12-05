package org.dustyroom.notes.be.io;

import lombok.Value;
import org.dustyroom.notes.be.models.ImagePlacement;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.PrintResolution;

@Value
public class TiffPage {
    long image;
    long background;
    long ink;
    Paper preset;
    Paper notebookDefault;
    int density;
    long original;
    ImagePlacement placement;
    PrintResolution resolution;
    String paperName;

    boolean isLayered() {
        return background != 0;
    }
}
