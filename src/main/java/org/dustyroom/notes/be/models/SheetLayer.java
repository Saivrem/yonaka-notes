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
import org.dustyroom.notes.be.io.TiffGeneration;
import org.dustyroom.notes.be.utils.RasterImages;

final class SheetLayer {
    @Getter(AccessLevel.PACKAGE)
    @Setter(AccessLevel.PACKAGE)
    private BufferedImage image;
    @Getter(AccessLevel.PACKAGE)
    private StoredPage stored;
    private TemporaryLayer temporary;
    private Object version = new Object();
    @Getter(AccessLevel.PACKAGE)
    private PaperEncoding encoding = new PaperEncoding();

    BufferedImage read() throws IOException {
        if (image != null || stored == null) {
            return image;
        }
        return stored.read(0);
    }

    void setStored(StoredPage value) {
        setStored(value, Runnable::run);
    }

    private void setStored(StoredPage value, Executor cleanup) {
        if (value == stored) {
            return;
        }
        if (value != null) {
            value.retain();
        }
        if (stored != null) {
            cleanup.execute(stored::release);
        }
        stored = value;
    }

    void change(BufferedImage value) {
        image = value;
        setStored(null);
        version = new Object();
        encoding = new PaperEncoding();
    }

    void attachBackground(StoredPage value) {
        setStored(value);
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
            try (TiffGeneration source = new TiffGeneration(path)) {
                setStored(new StoredPage(source, 0, offset, temporary));
            }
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
        target.setStored(stored);
        target.version = version;
        target.encoding = encoding;
        if (stored == null) {
            target.image = mutable && image != null ? RasterImages.copy(image) : image;
        }
    }

    void acceptSavedLayer(SheetLayer saved, Executor cleanup) {
        if (version == saved.version) {
            setStored(saved.stored, cleanup);
            encoding = saved.encoding;
            releaseOn(cleanup);
        }
    }

    private void releaseOn(Executor executor) {
        if (temporary != null) {
            executor.execute(temporary::release);
            temporary = null;
        }
    }

    void release() {
        setStored(null);
        releaseTemporary();
    }

    void releaseTemporary() {
        if (temporary != null) {
            temporary.release();
            temporary = null;
        }
    }
}
