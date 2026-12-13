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

    @EqualsAndHashCode.Include
    public Path getFile() {
        return source.getFile();
    }

    boolean isStaged() {
        return source.isLayer();
    }

    public void retain() {
        source.retain();
    }

    public void release() {
        source.close();
    }

    public ImageInputStream open(long directory) throws IOException {
        return source.open(directory);
    }

    public BufferedImage read(int previewSize) throws IOException {
        return TiffReader.readDirectory(this, previewSize);
    }
}
