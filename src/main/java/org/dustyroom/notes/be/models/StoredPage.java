package org.dustyroom.notes.be.models;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import javax.imageio.stream.ImageInputStream;
import org.dustyroom.notes.be.io.TiffGeneration;
import org.dustyroom.notes.be.io.TiffPreview;
import org.dustyroom.notes.be.io.TiffReader;

@Getter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class StoredPage {
    @Getter(AccessLevel.NONE)
    private final TiffGeneration source;
    @EqualsAndHashCode.Include
    private final int index;
    @EqualsAndHashCode.Include
    private final long offset;
    @Getter(AccessLevel.NONE)
    private final TemporaryLayer staged;

    StoredPage(TiffGeneration source, int index, long offset) {
        this(source, index, offset, null);
    }

    public StoredPage(Path file, int index, long offset) {
        this(new TiffGeneration(file), index, offset);
    }

    @EqualsAndHashCode.Include
    public Path getFile() {
        return source.getFile();
    }

    void pin() throws IOException {
        if (staged == null) {
            source.pin();
        }
    }

    public void retain() {
        source.retain();
        if (staged != null) {
            staged.retain();
        }
    }

    public void release() {
        source.close();
        if (staged != null) {
            staged.release();
        }
    }

    public ImageInputStream open(long directory) throws IOException {
        return source.open(directory);
    }

    public BufferedImage read(int previewSize) throws IOException {
        return preview(previewSize).getImage();
    }

    public TiffPreview preview(int size) throws IOException {
        return TiffReader.readDirectory(this, size);
    }
}
