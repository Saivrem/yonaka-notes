package org.dustyroom.notes.be.io;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.i18n.I18n;
import java.io.IOException;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import javax.imageio.stream.FileImageInputStream;
import javax.imageio.stream.FileImageOutputStream;
import javax.imageio.stream.ImageInputStream;
import org.dustyroom.notes.be.models.PrintResolution;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.ImagePlacement;

/** Classic TIFF directory links. ImageIO handles all pixel encoding and decoding. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class TiffLayers {
    static final int RASTER_DENSITY = 65000;
    static final int PAPER_NAME = 65002;
    static final int ORIGINAL_IFD = 65001;
    static final int SUB_IFDS = 330;
    static final String FORMAT = "Yonaka Notes/1 ";
    static final String PAPER = FORMAT + "Paper";
    static final String INK = FORMAT + "Ink";

    static final String ORIGINAL = FORMAT + "Original ";

    public static List<TiffPage> read(Path path) throws IOException {
        try (FileImageInputStream in = new FileImageInputStream(path.toFile())) {
            long offset = first(in);
            List<TiffPage> pages = new ArrayList<>();
            Set<Long> visited = new HashSet<>();
            while (offset != 0) {
                if (!visited.add(offset)) {
                    throw new IOException(I18n.text("error.cycle"));
                }
                TiffDirectory dir = directory(in, offset);
                String description = dir.getDescription();
                if (description.startsWith(FORMAT) && dir.getChildrenField() != 0) {
                    String[] fields = description.substring(FORMAT.length()).split(" ");
                    if (fields.length != 2) {
                        throw new IOException(I18n.text("error.description"));
                    }
                    in.seek(dir.getChildrenField());
                    long paper = in.readUnsignedInt();
                    long ink = in.readUnsignedInt();
                    TiffDirectory background = directory(in, paper);
                    TiffDirectory strokes = directory(in, ink);
                    if (!matches(background, dir, PAPER) || !matches(strokes, dir, INK)) {
                        throw new IOException(I18n.text("error.layers"));
                    }
                    try {
                        Paper defaultPaper = Paper.valueOf(fields[1]);
                        if (defaultPaper == Paper.IMAGE) {
                            throw new IOException(I18n.text("error.defaultImage"));
                        }
                        Paper preset = Paper.valueOf(fields[0]);
                        ImagePlacement placement = ImagePlacement.FIT;
                        if (dir.getOriginalField() != 0) {
                            TiffDirectory original = directory(in, dir.getOriginal());
                            if (preset != Paper.IMAGE || !original.getDescription().startsWith(ORIGINAL)) {
                                throw new IOException(I18n.text("error.source"));
                            }
                            String[] values = original.getDescription().substring(ORIGINAL.length()).split(" ");
                            if (values.length != 4) {
                                throw new IOException(I18n.text("error.placement"));
                            }
                            placement = new ImagePlacement(Integer.parseInt(values[0]), Integer.parseInt(values[1]),
                                    Integer.parseInt(values[2]), Integer.parseInt(values[3]));
                        }
                        pages.add(new TiffPage(offset, paper, ink, preset, defaultPaper, dir.getDensity(), dir.getOriginal(), placement, dir.getResolution(), preset == Paper.IMAGE ? dir.getPaperName() : null));
                    } catch (IllegalArgumentException failure) {
                        throw new IOException(I18n.text("error.paper"), failure);
                    }
                } else {
                    pages.add(new TiffPage(offset, 0, offset, Paper.PLAIN, Paper.PLAIN, 1, 0, ImagePlacement.FIT, dir.getResolution(), null));
                }
                offset = dir.getNext();
            }
            if (pages.isEmpty()) {
                throw new IOException(I18n.text("error.empty"));
            }
            return List.copyOf(pages);
        }
    }

    /** ImageIO writes each page and its layers as a sequence. Link the two children under their composite before publication. */
    static void link(Path path, int count) throws IOException {
        try (FileImageOutputStream file = new FileImageOutputStream(path.toFile())) {
            if (file.length() > 0xffffffffL) {
                throw new IOException(I18n.text("error.limit"));
            }
            long offset = first(file);
            for (int index = 0; index < count; index++) {
                TiffDirectory page = directory(file, offset);
                TiffDirectory paper = directory(file, page.getNext());
                TiffDirectory ink = directory(file, paper.getNext());
                if (page.getChildrenField() == 0 || !PAPER.equals(paper.getDescription()) || !INK.equals(ink.getDescription())) {
                    throw new IOException(I18n.text("error.link"));
                }
                file.seek(page.getChildrenField());
                file.writeInt((int) paper.getOffset());
                file.writeInt((int) ink.getOffset());
                long next = ink.getNext();
                if (page.getOriginalField() != 0) {
                    TiffDirectory original = directory(file, next);
                    if (!original.getDescription().startsWith(ORIGINAL)) {
                        throw new IOException(I18n.text("error.missing"));
                    }
                    file.seek(page.getOriginalField());
                    file.writeInt((int) original.getOffset());
                    file.seek(original.getNextField());
                    file.writeInt(0);
                    next = original.getNext();
                }
                file.seek(page.getNextField());
                file.writeInt((int) next);
                file.seek(paper.getNextField());
                file.writeInt(0);
                file.seek(ink.getNextField());
                file.writeInt(0);
                offset = next;
            }
            if (offset != 0) {
                throw new IOException(I18n.text("error.extra"));
            }
        }
    }

    private static boolean matches(TiffDirectory layer, TiffDirectory page, String role) {
        return role.equals(layer.getDescription()) && layer.getWidth() == page.getWidth() && layer.getHeight() == page.getHeight();
    }

    static long first(ImageInputStream in) throws IOException {
        int order = in.readUnsignedShort();
        if (order == 0x4949) {
            in.setByteOrder(ByteOrder.LITTLE_ENDIAN);
        } else if (order != 0x4d4d) {
            throw new IOException(I18n.text("error.byteOrder"));
        }
        if (in.readUnsignedShort() != 42) {
            throw new IOException(I18n.text("error.header"));
        }
        return in.readUnsignedInt();
    }

    private static TiffDirectory directory(ImageInputStream in, long offset) throws IOException {
        if (offset < 8 || offset >= in.length()) {
            throw new IOException(I18n.text("error.offset"));
        }
        in.seek(offset);
        int entries = in.readUnsignedShort();
        long nextField = offset + 2L + 12L * entries;
        in.seek(nextField);
        long next = in.readUnsignedInt();
        long children = 0;
        long originalField = 0;
        long original = 0;
        String description = "";
        String paperName = null;
        long width = 0;
        long height = 0;
        int density = 1;
        int unit = 2; // TIFF defaults to inches when ResolutionUnit is absent.
        long xNumerator = 0;
        long xDenominator = 0;
        long yNumerator = 0;
        long yDenominator = 0;
        for (int i = 0; i < entries; i++) {
            in.seek(offset + 2L + 12L * i);
            int tag = in.readUnsignedShort();
            int type = in.readUnsignedShort();
            long count = in.readUnsignedInt();
            long value = in.readUnsignedInt();
            if ((tag == 256 || tag == 257) && count == 1) {
                long size = value;
                if (type == 3) {
                    size = in.getByteOrder() == ByteOrder.LITTLE_ENDIAN ? value & 0xffff : value >>> 16;
                }
                if (tag == 256) {
                    width = size;
                } else {
                    height = size;
                }
            }
            if (tag == 296 && type == 3 && count == 1) {
                unit = (int) (in.getByteOrder() == ByteOrder.LITTLE_ENDIAN ? value & 0xffff : value >>> 16);
            }
            if ((tag == 282 || tag == 283) && type == 5 && count == 1 && value >= 8 && value <= in.length() - 8) {
                in.seek(value);
                if (tag == 282) {
                    xNumerator = in.readUnsignedInt();
                    xDenominator = in.readUnsignedInt();
                } else {
                    yNumerator = in.readUnsignedInt();
                    yDenominator = in.readUnsignedInt();
                }
            }
            if (tag == PAPER_NAME && type == 1 && count > 0 && count <= 1024) {
                long position = count <= 4 ? in.getStreamPosition() - 4 : value;
                if (position >= 8 && position <= in.length() - count) {
                    in.seek(position);
                    byte[] bytes = new byte[(int) count];
                    in.readFully(bytes);
                    paperName = new String(bytes, StandardCharsets.UTF_8);
                }
            }
            if (tag == ORIGINAL_IFD && type == 4 && count == 1) {
                originalField = in.getStreamPosition() - 4;
                original = value;
            }
            if (tag == RASTER_DENSITY && type == 4 && count == 1 && value == 2) {
                density = 2;
            }
            if (tag == SUB_IFDS && (type == 4 || type == 13) && count == 2) {
                children = value;
            }
            if (tag == 270 && type == 2 && count > 4 && count <= 128) {
                in.seek(value);
                byte[] bytes = new byte[(int) count];
                in.readFully(bytes);
                description = new String(bytes, StandardCharsets.US_ASCII).stripTrailing().replace("\0", "");
            }
        }
        PrintResolution resolution = null;
        if ((unit == 2 || unit == 3) && xNumerator > 0 && xDenominator > 0 && yNumerator > 0 && yDenominator > 0) {
            resolution = new PrintResolution(xNumerator, xDenominator, yNumerator, yDenominator, unit);
        }
        return new TiffDirectory(offset, nextField, next, children, description, width, height, density, originalField, original, resolution, paperName);
    }
}
