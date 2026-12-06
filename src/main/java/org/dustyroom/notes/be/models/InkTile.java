package org.dustyroom.notes.be.models;

import java.awt.image.BufferedImage;
import java.awt.image.DataBuffer;
import java.awt.image.WritableRaster;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

import static org.dustyroom.notes.be.models.InkEdit.TILE;

@Getter(AccessLevel.PACKAGE)
final class InkTile {
    private final int x;
    private final int y;
    private final int width;
    private final int height;
    private final BufferedImage before;
    @Setter(AccessLevel.PACKAGE)
    private BufferedImage after;

    InkTile(BufferedImage page, int x, int y) {
        this(page, x, y, Math.min(TILE, page.getWidth() - x), Math.min(TILE, page.getHeight() - y));
    }

    InkTile(BufferedImage page, int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        before = copy(page);
    }

    BufferedImage copy(BufferedImage page) {
        WritableRaster raster = page.getColorModel().createCompatibleWritableRaster(width, height);
        raster.setRect(page.getRaster().createChild(x, y, width, height, 0, 0, null));
        return new BufferedImage(page.getColorModel(), raster, page.isAlphaPremultiplied(), null);
    }

    Object samples(BufferedImage image) {
        return image.getRaster().getDataElements(0, 0, width, height, null);
    }

    long bytes() {
        return pixelBytes(before) + pixelBytes(after);
    }

    private long pixelBytes(BufferedImage image) {
        DataBuffer data = image.getRaster().getDataBuffer();
        return (long) data.getSize() * data.getNumBanks() * DataBuffer.getDataTypeSize(data.getDataType()) / 8;
    }
}
