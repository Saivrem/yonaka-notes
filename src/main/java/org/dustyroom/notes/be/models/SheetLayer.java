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

    BufferedImage read() throws IOException {
        if (image != null || stored == null) {
            return image;
        }
        return stored.read(0);
    }

    /** Keep the original samples available for Save while preparing one fast display raster. */
    BufferedImage prepareBackground() throws IOException {
        BufferedImage raster = read();
        if (raster == null || raster.getType() == BufferedImage.TYPE_INT_RGB
                || raster.getType() == BufferedImage.TYPE_INT_ARGB_PRE) {
            return raster;
        }
        if (image != null && RasterImages.isOpaqueRgb8(raster)) {
            // An imported RGB sheet can share the display pixels until it leaves the screen.
            image = RasterImages.displayCopy(raster);
            return image;
        }
        stage(false);
        image = null;
        return RasterImages.displayCopy(raster);
    }

    void stageOriginal(BufferedImage source) throws IOException {
        change(source);
        stage(true);
        image = null;
    }

    void changeBackground(BufferedImage rendered, BufferedImage source, SheetLayer original) {
        change(rendered);
        if (rendered == source) {
            setStored(original.getStored());
        }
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
        } catch (IOException | RuntimeException | Error failure) {
            Files.deleteIfExists(path);
            throw failure;
        }
    }

    /** Keep the exact TIFF layer, including any original JPEG tiles, for copies and Undo. */
    StoredPage stagePaper() throws IOException {
        if (stored == null) {
            stage(false);
        } else {
            stored.pin();
        }
        return stored;
    }

    void snapshotTo(SheetLayer target, boolean mutable) {
        target.setStored(stored);
        target.version = version;
        if (stored == null) {
            target.image = mutable && image != null ? RasterImages.copy(image) : image;
        }
    }

    void acceptSavedLayer(SheetLayer saved, Executor cleanup) {
        if (version == saved.version) {
            setStored(saved.stored, cleanup);
            releaseTemporary(cleanup);
        }
    }

    private void releaseTemporary(Executor executor) {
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
        releaseTemporary(Runnable::run);
    }
}
