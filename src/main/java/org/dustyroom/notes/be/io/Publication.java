package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import lombok.Getter;
import org.dustyroom.notes.be.i18n.LocalizedIOException;
import org.dustyroom.notes.be.persistence.FileStamp;
import org.dustyroom.notes.be.utils.DocumentPaths;

/**
 * Binds a destination to the directory entry opened or approved for replacement.
 * Successive saves to that destination share this object. Only the serial writer
 * advances the expected version, so a retry cannot adopt an unrelated replacement.
 */
public final class Publication {
    @Getter
    private final Path path;
    private FileStamp expected;

    private Publication(Path path, FileStamp expected) {
        this.path = path;
        this.expected = expected;
    }

    public static Publication create(Path path) {
        return new Publication(path.toAbsolutePath(), null);
    }

    public static Publication inspect(Path path) throws IOException {
        Path target = DocumentPaths.destination(path);
        return new Publication(target, stamp(target));
    }

    private static FileStamp stamp(Path path) throws IOException {
        try {
            return FileStamp.read(path);
        } catch (NoSuchFileException missing) {
            return null;
        }
    }

    public boolean replacesFile() {
        return expected != null;
    }

    void publish(Path staged) throws IOException {
        FileStamp next = FileStamp.read(staged);
        if (expected != null && replace(staged, path, expected, true)) {
            expected = next;
            return;
        }
        if (!createFile(staged, path)) {
            // A copy has its own file key. If it cannot be inspected, fail closed on the next Save.
            try {
                next = FileStamp.read(path);
            } catch (IOException failure) {
                next = null;
                System.getLogger(Publication.class.getName()).log(System.Logger.Level.WARNING,
                        "Could not identify published file " + path, failure);
            }
        }
        expected = next;
    }

    /**
     * The TIFF itself changes identity on replacement. Keep one stable lock file per directory,
     * including across process exits. Unlinking it could split concurrent writers across two locks.
     * The monitor serializes overlapping JVM locks. Encoding and copying happen outside both locks.
     */
    static synchronized boolean replace(Path staged, Path target, FileStamp expected, boolean allowMissing)
            throws IOException {
        Path guard = target.resolveSibling(".yonaka-save.lock");
        boolean committed = false;
        try (FileChannel channel = FileChannel.open(guard, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                LinkOption.NOFOLLOW_LINKS); FileLock lock = channel.lock()) {
            FileStamp current = stamp(target);
            if (current == null && allowMissing) {
                return false;
            }
            if (!expected.equals(current)) {
                throw new LocalizedIOException("file.changed");
            }
            Files.move(staged, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            committed = true;
        } catch (IOException failure) {
            if (!committed) {
                throw failure;
            }
            System.getLogger(Publication.class.getName()).log(System.Logger.Level.WARNING,
                    "Could not release publication lock " + guard, failure);
        }
        return true;
    }

    /** Creates a new entry without replacement. Returns true if it shares the staging file's identity. */
    public static boolean createFile(Path staged, Path target) throws IOException {
        try {
            // ATOMIC_MOVE alone can silently replace a file created since the Save dialog.
            Files.createLink(target, staged);
            return true;
        } catch (FileAlreadyExistsException occupied) {
            throw occupied;
        } catch (IOException | UnsupportedOperationException unavailable) {
            // Volumes such as FAT do not support hard links. Copy without replacement there.
            try {
                Files.copy(staged, target, LinkOption.NOFOLLOW_LINKS, StandardCopyOption.COPY_ATTRIBUTES);
                return false;
            } catch (IOException failure) {
                failure.addSuppressed(unavailable);
                throw failure;
            }
        }
    }

    /** A failed unlink must not turn a committed Save into a retry or obscure an encoding error. */
    static void cleanup(Path staged) {
        try {
            Files.deleteIfExists(staged);
        } catch (IOException failure) {
            System.getLogger(Publication.class.getName()).log(System.Logger.Level.WARNING,
                    "Could not remove staging file " + staged, failure);
        }
    }
}
