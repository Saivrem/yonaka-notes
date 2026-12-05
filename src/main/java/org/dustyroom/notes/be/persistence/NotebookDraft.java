package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.awt.image.BufferedImage;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.io.TiffWriter;
import org.dustyroom.notes.be.models.Notebook;

public final class NotebookDraft implements AutoCloseable {
    private final Path file;
    private final Path source;
    private FileChannel owner;

    public NotebookDraft(Path directory) {
        file = directory.resolve("draft.tif");
        source = directory.resolve("draft-source.tif");
    }

    public boolean reserved(Path target) throws IOException {
        Path path = target.toAbsolutePath().normalize();
        for (Path internal : new Path[]{file, source, file.resolveSibling("draft.lock")}) {
            if (path.equals(internal) || Files.exists(path) && Files.exists(internal) && Files.isSameFile(path, internal)) {
                return true;
            }
        }
        return false;
    }

    public void checkDocumentPath(Path path) throws IOException {
        if (reserved(path)) {
            throw new IOException(I18n.text("draft.reserved"));
        }
    }

    private void acquire() throws IOException {
        if (owner != null) {
            return;
        }
        Files.createDirectories(file.getParent());
        FileChannel channel = FileChannel.open(file.resolveSibling("draft.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            if (channel.tryLock() == null) {
                throw new IOException(I18n.text("draft.busy"));
            }
            owner = channel;
        } catch (OverlappingFileLockException failure) {
            throw new IOException(I18n.text("draft.busy"), failure);
        } finally {
            if (owner == null) {
                channel.close();
            }
        }
    }

    public Notebook restore() throws IOException {
        if (Files.notExists(file)) {
            return null;
        }
        acquire();
        try {
            // Inactive pages read lazily by TIFF offset. Keep their source stable across checkpoints.
            Files.copy(file, source, StandardCopyOption.REPLACE_EXISTING);
            return TiffReader.open(source);
        } catch (IOException | RuntimeException failure) {
            close();
            throw failure;
        }
    }

    public void write(Notebook notebook, BufferedImage activeInk) throws IOException {
        boolean firstWrite = owner == null;
        if (firstWrite) {
            acquire();
            if (!Files.notExists(file)) {
                close();
                throw new IOException(I18n.text("draft.busy"));
            }
        }
        try {
            TiffWriter.save(notebook, file, notebook.getId(), activeInk);
        } catch (IOException | RuntimeException failure) {
            if (firstWrite) {
                close();
            }
            throw failure;
        }
    }

    public void discard() throws IOException {
        if (owner != null) {
            Files.deleteIfExists(file);
            close();
        }
    }

    @Override
    public void close() throws IOException {
        if (owner != null) {
            try {
                Files.deleteIfExists(source);
            } finally {
                owner.close();
                owner = null;
            }
        }
    }
}
