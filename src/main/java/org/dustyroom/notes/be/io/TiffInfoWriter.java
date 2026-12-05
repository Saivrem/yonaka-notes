package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Objects;
import javax.imageio.stream.FileImageOutputStream;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.models.NotebookInfo;
import static java.nio.file.StandardCopyOption.*;

/** Updates tag 700 in a staged copy, retaining the original pixels, private tags and directory offsets. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class TiffInfoWriter {
    public static void save(Path path, NotebookInfo expected, NotebookInfo replacement) throws IOException {
        Path file = path.toRealPath();
        BasicFileAttributes before = Files.readAttributes(file, BasicFileAttributes.class);
        Path copy = Files.createTempFile(file.getParent(), ".yonaka-info-", ".tif");
        try {
            Files.copy(file, copy, REPLACE_EXISTING, COPY_ATTRIBUTES);
            if (!TiffReader.details(copy).getInfo().equals(expected)) {
                throw new IOException("Notebook details changed on disk");
            }
            try (FileImageOutputStream out = new FileImageOutputStream(copy.toFile())) {
                update(out, replacement);
            }
            if (!TiffReader.details(copy).getInfo().equals(replacement)) {
                throw new IOException("Could not verify saved notebook details");
            }
            BasicFileAttributes now = Files.readAttributes(file, BasicFileAttributes.class);
            if (before.size() != now.size() || !before.lastModifiedTime().equals(now.lastModifiedTime())
                    || !Objects.equals(before.fileKey(), now.fileKey())) {
                throw new IOException("Notebook changed on disk");
            }
            Files.move(copy, file, ATOMIC_MOVE, REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(copy);
        }
    }

    private static void update(FileImageOutputStream out, NotebookInfo info) throws IOException {
        long first = TiffLayers.first(out);
        out.seek(first);
        int count = out.readUnsignedShort();
        byte[] entries = new byte[count * 12];
        out.readFully(entries);
        long next = out.readUnsignedInt();
        int insertion = count;
        for (int i = 0; i < count; i++) {
            long entry = first + 2L + 12L * i;
            out.seek(entry);
            int tag = out.readUnsignedShort();
            if (tag == NotebookXmp.TAG) {
                int type = out.readUnsignedShort();
                long length = out.readUnsignedInt();
                long offset = length > 4 ? out.readUnsignedInt() : out.getStreamPosition();
                if (type != 1 || length > Integer.MAX_VALUE || offset + length > out.length()) {
                    throw new IOException("Invalid XMP field");
                }
                byte[] original = new byte[(int) length];
                out.seek(offset);
                out.readFully(original);
                byte[] updated = NotebookXmp.update(original, info);
                long target = updated.length <= length ? offset : alignedEnd(out);
                writePacket(out, target, updated);
                out.seek(entry + 4);
                out.writeInt(updated.length);
                out.writeInt((int) target);
                return;
            }
            if (tag > NotebookXmp.TAG) {
                insertion = i;
                break;
            }
        }
        if (count == 65535) {
            throw new IOException("TIFF directory is full");
        }
        byte[] updated = NotebookXmp.update(null, info);
        long target = alignedEnd(out);
        writePacket(out, target, updated);
        long directory = alignedEnd(out);
        checkSize(directory + entries.length + 18);
        out.seek(directory);
        out.writeShort(count + 1);
        out.write(entries, 0, insertion * 12);
        out.writeShort(NotebookXmp.TAG);
        out.writeShort(1);
        out.writeInt(updated.length);
        out.writeInt((int) target);
        out.write(entries, insertion * 12, entries.length - insertion * 12);
        out.writeInt((int) next);
        out.seek(4);
        out.writeInt((int) directory);
    }

    private static long alignedEnd(FileImageOutputStream out) throws IOException {
        return (out.length() + 1) & ~1L;
    }

    private static void writePacket(FileImageOutputStream out, long offset, byte[] packet) throws IOException {
        checkSize(offset + packet.length);
        out.seek(offset);
        out.write(packet);
    }

    private static void checkSize(long end) throws IOException {
        if (end > 0xffffffffL) {
            throw new IOException("Metadata exceeds the classic TIFF size limit");
        }
    }
}
