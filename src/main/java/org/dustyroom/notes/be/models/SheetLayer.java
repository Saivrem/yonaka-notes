package org.dustyroom.notes.be.models;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.concurrent.Executor;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.dustyroom.notes.be.io.JpegPaper;
import org.dustyroom.notes.be.io.TiffGeneration;
import org.dustyroom.notes.be.io.TiffWriter;
import org.dustyroom.notes.be.utils.RasterImages;

final class SheetLayer {
    @Getter(AccessLevel.PACKAGE)
    @Setter(AccessLevel.PACKAGE)
    private BufferedImage image;
    @Getter(AccessLevel.PACKAGE)
    private StoredPage stored;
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
        stage(false);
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

    private void change(BufferedImage value) {
        change(value, Runnable::run);
    }

    void change(BufferedImage value, Executor cleanup) {
        image = value;
        setStored(null, cleanup);
        version = new Object();
    }

    void stage(boolean independent) throws IOException {
        if (stored != null && (!independent || stored.isStaged())) {
            return;
        }
        writeLayer(null, independent);
    }

    /** Detach the fitted paper without recompressing its original JPEG tiles. */
    void stagePaper() throws IOException {
        if (stored != null && stored.isStaged()) {
            return;
        }
        writeLayer(JpegPaper.read(stored), true);
    }

    private void writeLayer(JpegPaper paper, boolean compress) throws IOException {
        if (image == null && stored == null) {
            return;
        }
        try (TiffGeneration layer = TiffGeneration.createLayer()) {
            long offset = paper == null
                    ? TiffWriter.stageRaster(read(), layer.getFile(), compress)
                    : paper.stage(layer.getFile());
            setStored(new StoredPage(layer, 0, offset));
        }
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
        }
    }

    void release() {
        setStored(null);
    }
}
