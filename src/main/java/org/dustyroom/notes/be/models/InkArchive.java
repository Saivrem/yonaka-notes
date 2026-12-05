package org.dustyroom.notes.be.models;

import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.awt.image.WritableRaster;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Array;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.zip.CRC32;
import java.util.zip.CheckedInputStream;
import java.util.zip.CheckedOutputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Session-only native raster samples. Each direction can be read independently. */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
final class InkArchive {
    @Getter(AccessLevel.PACKAGE)
    private final Path file;
    private final List<ColorModel> formats = new ArrayList<>();
    private final int count;
    private long midpoint;
    private long beforeChecksum;
    private long afterChecksum;

    static InkArchive write(Collection<InkTile> tiles) throws IOException {
        InkArchive archive = new InkArchive(Files.createTempFile("yonaka-undo-", ".bin"), tiles.size());
        try {
            archive.encode(tiles);
            return archive;
        } catch (IOException | RuntimeException failure) {
            archive.close();
            throw failure;
        }
    }

    private void encode(Collection<InkTile> tiles) throws IOException {
        CRC32 crc = new CRC32();
        try (OutputStream fileOut = Files.newOutputStream(file);
             CheckedOutputStream checked = new CheckedOutputStream(new BufferedOutputStream(fileOut), crc);
             MemoryCacheImageOutputStream out = new MemoryCacheImageOutputStream(checked)) {
            for (InkTile tile : tiles) {
                writeTile(out, tile.getX(), tile.getY(), tile.getBefore());
            }
            midpoint = out.getStreamPosition();
            beforeChecksum = crc.getValue();
            crc.reset();
            for (InkTile tile : tiles) {
                writeTile(out, tile.getX(), tile.getY(), tile.getAfter());
            }
            afterChecksum = crc.getValue();
        }
    }

    private void writeTile(MemoryCacheImageOutputStream out, int x, int y, BufferedImage image) throws IOException {
        ColorModel colors = image.getColorModel();
        int format = formats.indexOf(colors);
        if (format < 0) {
            format = formats.size();
            formats.add(colors);
        }
        out.writeInt(x);
        out.writeInt(y);
        out.writeInt(format);
        out.writeByte(image.getWidth());
        out.writeByte(image.getHeight());
        Object samples = image.getRaster().getDataElements(0, 0, image.getWidth(), image.getHeight(), null);
        int length = Array.getLength(samples);
        switch (samples) {
            case byte[] values -> out.write(values);
            case short[] values -> out.writeShorts(values, 0, length);
            case int[] values -> out.writeInts(values, 0, length);
            case float[] values -> out.writeFloats(values, 0, length);
            case double[] values -> out.writeDoubles(values, 0, length);
            default -> throw new IOException("Unsupported undo raster");
        }
        out.flushBefore(out.getStreamPosition());
    }

    Consumer<BufferedImage> read(BufferedImage page, boolean forward) throws IOException {
        CRC32 crc = new CRC32();
        List<InkPatch> patches = new ArrayList<>(count);
        try (InputStream fileIn = Files.newInputStream(file)) {
            if (forward) {
                fileIn.skipNBytes(midpoint);
            }
            // Buffer below the checksum so read-ahead cannot include the other direction.
            try (CheckedInputStream checked = new CheckedInputStream(new BufferedInputStream(fileIn), crc);
                 MemoryCacheImageInputStream in = new MemoryCacheImageInputStream(checked)) {
                for (int i = 0; i < count; i++) {
                    int x = in.readInt();
                    int y = in.readInt();
                    int format = in.readInt();
                    int width = in.readUnsignedByte();
                    int height = in.readUnsignedByte();
                    if (width < 1 || width > InkEdit.TILE || height < 1 || height > InkEdit.TILE
                            || x < 0 || x > page.getWidth() - width || y < 0 || y > page.getHeight() - height
                            || format < 0 || format >= formats.size()) {
                        throw new IOException("Invalid undo tile");
                    }
                    ColorModel colors = formats.get(format);
                    WritableRaster raster = colors.createCompatibleWritableRaster(width, height);
                    Object samples = raster.getDataElements(0, 0, width, height, null);
                    int length = Array.getLength(samples);
                    switch (samples) {
                        case byte[] values -> in.readFully(values);
                        case short[] values -> in.readFully(values, 0, length);
                        case int[] values -> in.readFully(values, 0, length);
                        case float[] values -> in.readFully(values, 0, length);
                        case double[] values -> in.readFully(values, 0, length);
                        default -> throw new IOException("Unsupported undo raster");
                    }
                    raster.setDataElements(0, 0, width, height, samples);
                    patches.add(new InkPatch(x, y, new BufferedImage(colors, raster, colors.isAlphaPremultiplied(), null)));
                    in.flushBefore(in.getStreamPosition());
                }
            }
        }
        if (crc.getValue() != (forward ? afterChecksum : beforeChecksum)) {
            throw new IOException("Damaged undo data");
        }
        return target -> {
            for (InkPatch patch : patches) {
                InkEdit.applyTile(target, patch.getX(), patch.getY(), patch.getImage());
            }
        };
    }

    void close() {
        try {
            Files.deleteIfExists(file);
        } catch (IOException failure) {
            file.toFile().deleteOnExit();
        }
    }
}
