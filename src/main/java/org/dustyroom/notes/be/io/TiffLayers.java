package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import javax.imageio.stream.FileImageInputStream;
import javax.imageio.stream.FileImageOutputStream;
import javax.imageio.stream.ImageInputStream;
import org.dustyroom.notes.be.models.Paper;

/** Classic TIFF directory links. ImageIO handles all pixel encoding and decoding. */
public final class TiffLayers {
    static final int RASTER_DENSITY = 65000;
    static final int SUB_IFDS = 330;
    static final String FORMAT = "Yonaka Notes/1 ";
    static final String PAPER = FORMAT + "Paper";
    static final String INK = FORMAT + "Ink";

    public record Page(long image, long background, long ink, Paper preset, Paper notebookDefault, int density) {
        boolean layered() {
            return background != 0;
        }
    }

    private record Directory(long offset, long nextField, long next, long childrenField, String description, long width, long height, int density) { }

    private TiffLayers() { }

    public static List<Page> read(Path path) throws IOException {
        try (FileImageInputStream in = new FileImageInputStream(path.toFile())) {
            long offset = first(in);
            List<Page> pages = new ArrayList<>();
            Set<Long> visited = new HashSet<>();
            while (offset != 0) {
                if (!visited.add(offset)) {
                    throw new IOException("Circular TIFF page directory");
                }
                Directory dir = directory(in, offset);
                String description = dir.description();
                if (description.startsWith(FORMAT) && dir.childrenField() != 0) {
                    String[] fields = description.substring(FORMAT.length()).split(" ");
                    if (fields.length != 2) {
                        throw new IOException("Invalid Yonaka page description");
                    }
                    if (dir.width() % dir.density() != 0 || dir.height() % dir.density() != 0) {
                        throw new IOException("Page dimensions do not match the Yonaka raster density");
                    }
                    in.seek(dir.childrenField());
                    long paper = in.readUnsignedInt();
                    long ink = in.readUnsignedInt();
                    Directory background = directory(in, paper);
                    Directory strokes = directory(in, ink);
                    if (!matches(background, dir, PAPER) || !matches(strokes, dir, INK)) {
                        throw new IOException("Invalid Yonaka page layers");
                    }
                    try {
                        Paper defaultPaper = Paper.valueOf(fields[1]);
                        if (defaultPaper == Paper.IMAGE) {
                            throw new IOException("An image cannot be the notebook default paper");
                        }
                        pages.add(new Page(offset, paper, ink, Paper.valueOf(fields[0]), defaultPaper, dir.density()));
                    } catch (IllegalArgumentException failure) {
                        throw new IOException("Unknown Yonaka paper preset", failure);
                    }
                } else {
                    pages.add(new Page(offset, 0, offset, Paper.PLAIN, Paper.PLAIN, 1));
                }
                offset = dir.next();
            }
            if (pages.isEmpty()) {
                throw new IOException("TIFF contains no pages");
            }
            return List.copyOf(pages);
        }
    }

    /** ImageIO writes triples as a sequence. Link the two children under their composite before publication. */
    static void link(Path path, int count) throws IOException {
        try (FileImageOutputStream file = new FileImageOutputStream(path.toFile())) {
            if (file.length() > 0xffffffffL) {
                throw new IOException("Notebook exceeds classic TIFF size limit");
            }
            long offset = first(file);
            for (int index = 0; index < count; index++) {
                Directory page = directory(file, offset);
                Directory paper = directory(file, page.next());
                Directory ink = directory(file, paper.next());
                if (page.childrenField() == 0 || !PAPER.equals(paper.description()) || !INK.equals(ink.description())) {
                    throw new IOException("Could not link TIFF layers");
                }
                file.seek(page.childrenField());
                file.writeInt((int) paper.offset());
                file.writeInt((int) ink.offset());
                file.seek(page.nextField());
                file.writeInt((int) ink.next());
                file.seek(paper.nextField());
                file.writeInt(0);
                file.seek(ink.nextField());
                file.writeInt(0);
                offset = ink.next();
            }
            if (offset != 0) {
                throw new IOException("Unexpected extra TIFF directories");
            }
        }
    }

    private static boolean matches(Directory layer, Directory page, String role) {
        return role.equals(layer.description()) && layer.width() == page.width() && layer.height() == page.height();
    }

    private static long first(ImageInputStream in) throws IOException {
        int order = in.readUnsignedShort();
        if (order == 0x4949) {
            in.setByteOrder(ByteOrder.LITTLE_ENDIAN);
        } else if (order != 0x4d4d) {
            throw new IOException("Invalid TIFF byte order");
        }
        if (in.readUnsignedShort() != 42) {
            throw new IOException("Unsupported TIFF header");
        }
        return in.readUnsignedInt();
    }

    private static Directory directory(ImageInputStream in, long offset) throws IOException {
        if (offset < 8 || offset >= in.length()) {
            throw new IOException("Invalid TIFF directory offset");
        }
        in.seek(offset);
        int entries = in.readUnsignedShort();
        long nextField = offset + 2L + 12L * entries;
        in.seek(nextField);
        long next = in.readUnsignedInt();
        long children = 0;
        String description = "";
        long width = 0;
        long height = 0;
        int density = 1;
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
        return new Directory(offset, nextField, next, children, description, width, height, density);
    }
}
