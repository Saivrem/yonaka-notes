package org.dustyroom.notes.be.io;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import lombok.Getter;
import org.dustyroom.notes.be.i18n.LocalizedIOException;
import org.dustyroom.notes.be.persistence.FileStamp;

/** One version shared by the live notebook, its snapshots and outstanding image readers. */
public final class TiffGeneration implements AutoCloseable {
    @Getter
    private final Path file;
    private final Object pinLock = new Object();
    private Path backing;
    private int references = 1;
    private int fileReaders;

    public TiffGeneration(Path file) {
        this.file = file;
    }

    /** A detached layer owns its file from creation until the last reader closes. */
    public static TiffGeneration createLayer() throws IOException {
        TiffGeneration layer = new TiffGeneration(Files.createTempFile("yonaka-page-", ".tif"));
        layer.backing = layer.file;
        return layer;
    }

    public synchronized boolean isLayer() {
        return file.equals(backing);
    }

    public synchronized TiffGeneration retain() {
        if (references == 0) {
            throw new IllegalStateException("Released TIFF generation");
        }
        references++;
        return this;
    }

    public void pin() throws IOException {
        synchronized (this) {
            if (references == 0) {
                throw new IOException("Released TIFF generation");
            }
            retain();
        }
        try {
            synchronized (pinLock) {
                if (backing == null) {
                    // Do the potentially large copy without holding the lock used by the editor.
                    Path copy = copyToTemporaryFile(file);
                    synchronized (this) {
                        backing = copy;
                    }
                }
                synchronized (this) {
                    // Original file handles must close before atomic replacement on Windows.
                    while (fileReaders != 0) {
                        try {
                            wait();
                        } catch (InterruptedException failure) {
                            Thread.currentThread().interrupt();
                            throw new IOException("Interrupted while retaining the TIFF source", failure);
                        }
                    }
                }
            }
        } finally {
            close();
        }
    }

    /** Check the actual TIFF, including changes behind an unchanged symbolic link. */
    void capture(FileStamp expected) throws IOException {
        if (!Files.isRegularFile(file)) {
            throw new LocalizedIOException("error.unrecognized");
        }
        pin();
        if (!expected.equals(FileStamp.read(file.toRealPath()))) {
            throw new LocalizedIOException("file.changedDuringOpen");
        }
    }

    synchronized Path readPath() {
        return backing == null ? file : backing;
    }

    static TiffGeneration published(Path file, Path staging) throws IOException {
        TiffGeneration generation = new TiffGeneration(file);
        generation.backing = copyToTemporaryFile(staging);
        return generation;
    }

    private static Path copyToTemporaryFile(Path source) throws IOException {
        Path copy = Files.createTempFile("yonaka-source-", ".tif");
        try (InputStream input = Files.newInputStream(source);
             OutputStream output = Files.newOutputStream(copy)) {
            // Reject non-TIFF input before copying its body. Never reopen the path between reads.
            byte[] header = input.readNBytes(8);
            try (ImageInputStream prefix = new MemoryCacheImageInputStream(new ByteArrayInputStream(header))) {
                TiffLayers.first(prefix);
            }
            output.write(header);
            input.transferTo(output);
            return copy;
        } catch (IOException | RuntimeException | Error failure) {
            Files.deleteIfExists(copy);
            throw failure;
        }
    }

    public ImageInputStream open(long directory) throws IOException {
        Path copy;
        synchronized (this) {
            if (references == 0) {
                throw new IOException("Released TIFF generation");
            }
            retain();
            copy = backing;
            if (copy == null) {
                fileReaders++;
            }
        }

        // Each reader owns its handle. Cancelling a thumbnail cannot close another reader's file.
        Runnable release = copy == null ? this::readerClosed : this::close;
        try {
            return new DirectoryInput(copy == null ? file : copy, directory, release);
        } catch (IOException | RuntimeException | Error failure) {
            release.run();
            throw failure;
        }
    }

    private synchronized void readerClosed() {
        fileReaders--;
        notifyAll();
        close();
    }

    @Override
    public synchronized void close() {
        if (references == 0) {
            return;
        }
        if (--references == 0 && backing != null) {
            StagedFile.discardTemporary(backing);
            backing = null;
        }
    }
}
