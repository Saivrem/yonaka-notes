package org.dustyroom.notes.be.models;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.dustyroom.notes.be.io.TiffWriter;
import org.dustyroom.notes.be.models.Notebook.StoredPage;

/** Session state follows the sheet when its position changes. */
final class NotebookSheet {
    final Layer ink = new Layer();
    Layer background = new Layer();
    Layer original = new Layer();
    Paper paper;
    String paperName;
    ImagePlacement placement = ImagePlacement.FIT;
    PrintResolution resolution;
    int density = 1;
    long revision;
    long saved;

    void clearPaper() {
        paper = null;
        paperName = null;
        placement = ImagePlacement.FIT;
        background.reset();
        original.reset();
    }

    void release() {
        ink.release();
        background.release();
        original.release();
    }

    static final class Layer {
        BufferedImage image;
        StoredPage stored;
        private Path temporary;

        BufferedImage read() throws IOException {
            if (image != null || stored == null) {
                return image;
            }
            return stored.read(0);
        }

        void change(BufferedImage value) {
            image = value;
            stored = null;
        }

        void reset() {
            change(null);
        }

        void stage(boolean independent) throws IOException {
            if (stored != null && (!independent || stored.file().equals(temporary))) {
                return;
            }
            BufferedImage raster = read();
            if (raster == null) {
                return;
            }
            if (temporary == null) {
                temporary = Files.createTempFile("yonaka-page-", ".tif");
            }
            long offset = TiffWriter.stageRaster(raster, temporary);
            stored = new StoredPage(temporary, 0, offset);
        }

        void release() {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException failure) {
                    temporary.toFile().deleteOnExit();
                }
                temporary = null;
            }
        }
    }
}
