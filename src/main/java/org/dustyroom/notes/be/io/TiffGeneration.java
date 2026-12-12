package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.stream.ImageInputStream;
import lombok.Getter;

import static java.nio.file.StandardOpenOption.DELETE_ON_CLOSE;
import static java.nio.file.StandardOpenOption.READ;
import static java.nio.file.StandardOpenOption.WRITE;

/** One version shared by the live notebook, its snapshots and outstanding image readers. */
public final class TiffGeneration implements AutoCloseable {
    @Getter
    private final Path file;
    private final Object pinLock = new Object();
    private byte[] bytes;
    private FileChannel backing;
    private int references = 1;
    private int fileReaders;

    public TiffGeneration(Path file) {
        this.file = file;
    }

    public synchronized TiffGeneration retain() {
        if (references == 0) {
            throw new IllegalStateException("Released TIFF generation");
        }
        references++;
        return this;
    }

    public void pin() throws IOException {
        pin(file, memoryLimit());
    }

    private static long memoryLimit() {
        Runtime heap = Runtime.getRuntime();
        long available = heap.maxMemory() - heap.totalMemory() + heap.freeMemory();
        // Leave room for active rasters, waiting snapshots and the TIFF encoder.
        return Math.min(Integer.MAX_VALUE - 8L, available / 4);
    }

    void pin(Path source, long memoryLimit) throws IOException {
        synchronized (this) {
            if (references == 0) {
                throw new IOException("Released TIFF generation");
            }
            retain();
        }
        try {
            synchronized (pinLock) {
                if (bytes == null && backing == null) {
                    // Do the potentially large copy without holding the lock used by the editor.
                    if (Files.size(source) <= memoryLimit) {
                        byte[] content = Files.readAllBytes(source);
                        synchronized (this) {
                            bytes = content;
                        }
                    } else {
                        FileChannel copy = copyToTemporaryFile(source);
                        synchronized (this) {
                            backing = copy;
                        }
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

    static TiffGeneration published(Path file, Path staging) throws IOException {
        TiffGeneration generation = new TiffGeneration(file);
        try {
            generation.pin(staging, memoryLimit());
            return generation;
        } catch (IOException | RuntimeException | Error failure) {
            generation.close();
            throw failure;
        }
    }

    private static FileChannel copyToTemporaryFile(Path source) throws IOException {
        Path path = Files.createTempFile("yonaka-source-", ".tif");
        FileChannel copy;
        try {
            copy = FileChannel.open(path, READ, WRITE, DELETE_ON_CLOSE);
        } catch (IOException | RuntimeException | Error failure) {
            Files.deleteIfExists(path);
            throw failure;
        }
        try (InputStream input = Files.newInputStream(source)) {
            input.transferTo(Channels.newOutputStream(copy));
            return copy;
        } catch (IOException | RuntimeException | Error failure) {
            copy.close();
            throw failure;
        }
    }

    public ImageInputStream open(long directory) throws IOException {
        byte[] content;
        FileChannel copy;
        boolean original;
        synchronized (this) {
            if (references == 0) {
                throw new IOException("Released TIFF generation");
            }
            retain();
            content = bytes;
            copy = backing;
            original = content == null && copy == null;
            if (original) {
                fileReaders++;
            }
        }

        Runnable release = original ? this::readerClosed : this::close;
        try {
            FileChannel channel = original ? FileChannel.open(file) : copy;
            return new DirectoryInput(content, channel, original, directory, release);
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
        if (--references == 0) {
            bytes = null;
            if (backing != null) {
                try {
                    backing.close();
                } catch (IOException failure) {
                    System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING,
                            "Could not close the temporary TIFF source", failure);
                }
                backing = null;
            }
        }
    }
}
