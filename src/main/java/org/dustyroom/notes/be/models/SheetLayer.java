package org.dustyroom.notes.be.models;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Executor;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.dustyroom.notes.be.io.TiffWriter;
import org.dustyroom.notes.be.utils.RasterImages;

final class SheetLayer {
    @Getter(AccessLevel.PACKAGE)
    @Setter(AccessLevel.PACKAGE)
    private BufferedImage image;
    @Getter(AccessLevel.PACKAGE)
    @Setter(AccessLevel.PACKAGE)
    private StoredPage stored;
    private TemporaryLayer temporary;
    @Getter(AccessLevel.PACKAGE)
    private PaperEncoding encoding = new PaperEncoding();

    BufferedImage read() throws IOException {
        if (image != null || stored == null) {
            return image;
        }
        return stored.read(0);
    }

    void change(BufferedImage value) {
        image = value;
        stored = null;
        encoding = new PaperEncoding();
    }

    void attachBackground(StoredPage value) {
        stored = value;
        encoding = new PaperEncoding();
    }

    void reset() {
        change(null);
    }

    void stage(boolean independent) throws IOException {
        if (stored != null && (!independent || temporary != null && stored.getFile().equals(temporary.getPath()))) {
            return;
        }
        BufferedImage raster = read();
        if (raster == null) {
            return;
        }
        Path path = Files.createTempFile("yonaka-page-", ".tif");
        try {
            long offset = TiffWriter.stageRaster(raster, path);
            release();
            temporary = new TemporaryLayer(path);
            stored = new StoredPage(path, 0, offset);
        } catch (IOException | RuntimeException failure) {
            Files.deleteIfExists(path);
            throw failure;
        }
    }

    void stagePaper() throws IOException {
        encoding.retainStored(stored);
        stage(true);
    }

    void sharePaperEncoding(SheetLayer target) {
        target.encoding = encoding;
    }

    void snapshotTo(SheetLayer target, boolean mutable) {
        target.stored = stored;
        target.encoding = encoding;
        if (stored == null) {
            target.image = mutable && image != null ? RasterImages.copy(image) : image;
        } else if (temporary != null && stored.getFile().equals(temporary.getPath())) {
            target.temporary = temporary.retain();
        }
    }

    void releaseOn(Executor executor) {
        if (temporary != null) {
            executor.execute(temporary::release);
            temporary = null;
        }
    }

    void release() {
        if (temporary != null) {
            temporary.release();
            temporary = null;
        }
    }
}
