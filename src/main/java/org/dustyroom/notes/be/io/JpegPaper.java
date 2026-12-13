package org.dustyroom.notes.be.io;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.plugins.tiff.TIFFDirectory;
import javax.imageio.plugins.tiff.TIFFField;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.FileImageOutputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import org.dustyroom.notes.be.models.StoredPage;

import static javax.imageio.plugins.tiff.BaselineTIFFTagSet.*;
import static javax.imageio.plugins.tiff.TIFFTag.*;

/** Independent baseline JPEG tiles in a standard TIFF YCbCr image directory. */
public final class JpegPaper {
    static final float QUALITY = 0.85f;
    private static final String SOFTWARE = "Yonaka Notes JPEG tiles/1";
    private static final int TILE = 512;
    private static final byte[] DESCRIPTION = (TiffLayers.PAPER + "\0").getBytes(StandardCharsets.US_ASCII);
    private final int width;
    private final int height;
    private final int tileWidth;
    private final int tileHeight;
    private final byte[][] tiles;

    private JpegPaper(int width, int height) {
        this.width = width;
        this.height = height;
        tileWidth = tileSize(width);
        tileHeight = tileSize(height);
        tiles = new byte[Math.multiplyExact(Math.ceilDiv(width, tileWidth), Math.ceilDiv(height, tileHeight))][];
    }

    private static int tileSize(int extent) {
        return Math.ceilDiv(Math.min(extent, TILE), 16) * 16;
    }

    private static int dimension(TIFFDirectory directory, int tag) throws IOException {
        TIFFField field = directory.getTIFFField(tag);
        if (field == null || field.getCount() != 1 || field.getAsLong(0) <= 0 || field.getAsLong(0) > Integer.MAX_VALUE) {
            throw new IOException("Invalid JPEG paper dimensions");
        }
        return field.getAsInt(0);
    }

    public static JpegPaper encode(BufferedImage image) throws IOException {
        JpegPaper paper = new JpegPaper(image.getWidth(), image.getHeight());
        ImageWriter writer = ImageIO.getImageWritersByFormatName("JPEG").next();
        try {
            ImageWriteParam params = writer.getDefaultWriteParam();
            params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            params.setCompressionQuality(QUALITY);
            BufferedImage tile = new BufferedImage(paper.tileWidth, paper.tileHeight, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = tile.createGraphics();
            try {
                g.setColor(Color.WHITE);
                int index = 0;
                for (int y = 0; y < image.getHeight(); y += paper.tileHeight) {
                    for (int x = 0; x < image.getWidth(); x += paper.tileWidth) {
                        g.fillRect(0, 0, tile.getWidth(), tile.getHeight());
                        g.drawImage(image, -x, -y, null);
                        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                        try (MemoryCacheImageOutputStream stream = new MemoryCacheImageOutputStream(bytes)) {
                            writer.setOutput(stream);
                            writer.write(null, new IIOImage(tile, null, null), params);
                        }
                        paper.tiles[index++] = bytes.toByteArray();
                    }
                }
            } finally {
                g.dispose();
            }
        } finally {
            writer.dispose();
        }
        return paper;
    }

    public static JpegPaper read(StoredPage stored) throws IOException {
        if (stored == null) {
            return null;
        }
        TIFFDirectory directory;
        try (TiffSource source = new TiffSource(stored)) {
            directory = source.metadata();
        }
        TIFFField marker = directory.getTIFFField(TAG_SOFTWARE);
        if (marker == null || !SOFTWARE.equals(marker.getAsString(0))) {
            return null;
        }

        int width = dimension(directory, TAG_IMAGE_WIDTH);
        int height = dimension(directory, TAG_IMAGE_LENGTH);
        int tileWidth = dimension(directory, TAG_TILE_WIDTH);
        int tileHeight = dimension(directory, TAG_TILE_LENGTH);
        TIFFField offsets = directory.getTIFFField(TAG_TILE_OFFSETS);
        TIFFField sizes = directory.getTIFFField(TAG_TILE_BYTE_COUNTS);
        long count = (long) Math.ceilDiv(width, tileWidth) * Math.ceilDiv(height, tileHeight);
        if (offsets == null || sizes == null || offsets.getCount() != count || sizes.getCount() != count
                || tileWidth != tileSize(width) || tileHeight != tileSize(height)) {
            throw new IOException("Invalid JPEG paper tiles");
        }
        JpegPaper paper = new JpegPaper(width, height);
        try (ImageInputStream in = stored.open(0)) {
            for (int i = 0; i < paper.tiles.length; i++) {
                long start = offsets.getAsLong(i);
                long size = sizes.getAsLong(i);
                if (start < 8 || size <= 0 || size > Integer.MAX_VALUE || start > in.length() - size) {
                    throw new IOException("Invalid JPEG tile range");
                }
                byte[] bytes = new byte[(int) size];
                in.seek(start);
                in.readFully(bytes);
                paper.tiles[i] = bytes;
            }
        }
        return paper;
    }

    /** Store just this directory and its unchanged JPEG tiles in an empty layer file. */
    public long stage(Path file) throws IOException {
        try (FileImageOutputStream out = new FileImageOutputStream(file.toFile())) {
            out.writeShort(0x4d4d);
            out.writeShort(42);
            out.writeInt(0);
            long offset = append(out);
            out.seek(4);
            out.writeInt((int) offset);
            return offset;
        }
    }

    /** Append tile data and its classic TIFF directory, returning the new IFD offset. */
    long append(FileImageOutputStream out) throws IOException {
        out.seek(out.length());
        int[] offsets = new int[tiles.length];
        for (int i = 0; i < tiles.length; i++) {
            offsets[i] = position(out);
            out.write(tiles[i]);
        }
        if ((out.getStreamPosition() & 1) != 0) {
            out.writeByte(0);
        }
        int bits = position(out);
        out.writeShort(8);
        out.writeShort(8);
        out.writeShort(8);
        byte[] software = (SOFTWARE + "\0").getBytes(StandardCharsets.US_ASCII);
        int softwareOffset = position(out);
        out.write(software);
        int description = position(out);
        out.write(DESCRIPTION);
        if ((out.getStreamPosition() & 1) != 0) {
            out.writeByte(0);
        }
        int starts = offsets[0];
        int sizes = tiles[0].length;
        if (tiles.length > 1) {
            starts = position(out);
            for (int offset : offsets) {
                out.writeInt(offset);
            }
            sizes = position(out);
            for (byte[] tile : tiles) {
                out.writeInt(tile.length);
            }
        }
        long directory = Integer.toUnsignedLong(position(out));
        out.writeShort(13);
        field(out, TAG_IMAGE_WIDTH, TIFF_LONG, 1, width);
        field(out, TAG_IMAGE_LENGTH, TIFF_LONG, 1, height);
        field(out, TAG_BITS_PER_SAMPLE, TIFF_SHORT, 3, bits);
        field(out, TAG_COMPRESSION, TIFF_SHORT, 1, 7);
        field(out, TAG_PHOTOMETRIC_INTERPRETATION, TIFF_SHORT, 1, 6);
        field(out, TAG_IMAGE_DESCRIPTION, TIFF_ASCII, DESCRIPTION.length, description);
        field(out, TAG_SAMPLES_PER_PIXEL, TIFF_SHORT, 1, 3);
        field(out, TAG_PLANAR_CONFIGURATION, TIFF_SHORT, 1, 1);
        field(out, TAG_SOFTWARE, TIFF_ASCII, software.length, softwareOffset);
        field(out, TAG_TILE_WIDTH, TIFF_LONG, 1, tileWidth);
        field(out, TAG_TILE_LENGTH, TIFF_LONG, 1, tileHeight);
        field(out, TAG_TILE_OFFSETS, TIFF_LONG, tiles.length, starts);
        field(out, TAG_TILE_BYTE_COUNTS, TIFF_LONG, tiles.length, sizes);
        out.writeInt(0);
        position(out);
        return directory;
    }

    private static int position(FileImageOutputStream out) throws IOException {
        long offset = out.getStreamPosition();
        if (offset > 0xffffffffL) {
            throw new IOException("Classic TIFF offset exceeds 4 GiB");
        }
        return (int) offset;
    }

    private static void field(FileImageOutputStream out, int tag, int type, int count, int value) throws IOException {
        out.writeShort(tag);
        out.writeShort(type);
        out.writeInt(count);
        if (type == TIFF_SHORT && count == 1) {
            out.writeShort(value);
            out.writeShort(0);
        } else {
            out.writeInt(value);
        }
    }
}
