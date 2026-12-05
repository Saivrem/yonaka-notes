package org.dustyroom.notes.be.models;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import lombok.Value;
import org.dustyroom.notes.be.io.TiffPreview;
import org.dustyroom.notes.be.io.TiffReader;

@Value
public class StoredPage {
    Path file;
    int index;
    long offset;

    public BufferedImage read(int previewSize) throws IOException {
        return preview(previewSize).getImage();
    }

    public TiffPreview preview(int size) throws IOException {
        return TiffReader.readDirectory(file, offset, size);
    }
}
