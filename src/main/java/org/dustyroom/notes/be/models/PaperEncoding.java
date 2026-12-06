package org.dustyroom.notes.be.models;

import java.awt.image.BufferedImage;
import java.io.IOException;
import org.dustyroom.notes.be.io.JpegPaper;

/** Shared by snapshots of the same paper revision. */
final class PaperEncoding {
    private JpegPaper jpeg;

    synchronized JpegPaper encode(BufferedImage image, StoredPage stored) throws IOException {
        if (jpeg == null) {
            JpegPaper saved = JpegPaper.read(stored);
            if (saved != null) {
                return saved;
            }
            jpeg = JpegPaper.encode(image);
        }
        return jpeg;
    }

    synchronized void retainStored(StoredPage stored) throws IOException {
        if (jpeg == null) {
            jpeg = JpegPaper.read(stored);
        }
    }
}
