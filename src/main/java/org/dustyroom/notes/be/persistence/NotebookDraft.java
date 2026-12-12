package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.awt.image.BufferedImage;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import lombok.Getter;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.io.TiffWriter;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.utils.DocumentPaths;

public final class NotebookDraft implements AutoCloseable {
    @Getter
    private final Path file;
    private final Path source;
    private FileChannel owner;
    private volatile Notebook document;

    public NotebookDraft(Path directory) {
        file = directory.resolve("draft.tif");
        source = directory.resolve("draft-source.tif");
    }

    public boolean reserved(Path target) throws IOException {
        Path path = target.toAbsolutePath().normalize();
        for (Path internal : new Path[]{file, source, file.resolveSibling("draft.lock")}) {
            if (DocumentPaths.readsDestination(internal, path)
                    || Files.exists(path) && Files.exists(internal) && Files.isSameFile(path, internal)) {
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
            Notebook restored = TiffReader.open(file);
            try {
                // Later checkpoints replace this same file while inactive pages still read lazily.
                restored.pinSource();
                document = restored;
                return restored;
            } catch (IOException | RuntimeException failure) {
                restored.close();
                throw failure;
            }
        } catch (IOException | RuntimeException failure) {
            close();
            throw failure;
        }
    }

    public void write(Notebook notebook, BufferedImage activeInk) throws IOException {
        write(notebook, notebook, activeInk);
    }

    public boolean owns(Notebook notebook) {
        return notebook != null && document == notebook;
    }

    public void writeSnapshot(Notebook notebook, Notebook snapshot) throws IOException {
        write(notebook, snapshot, null);
    }

    private void write(Notebook notebook, Notebook snapshot, BufferedImage activeInk) throws IOException {
        if (document != null && !owns(notebook)) {
            throw new IOException(I18n.text("draft.busy"));
        }
        boolean firstWrite = owner == null;
        if (firstWrite) {
            acquire();
            if (!Files.notExists(file)) {
                close();
                throw new IOException(I18n.text("draft.busy"));
            }
        }
        try {
            TiffWriter.save(snapshot, file, snapshot.getId(), activeInk);
            document = notebook;
        } catch (IOException | RuntimeException failure) {
            if (firstWrite) {
                close();
            }
            throw failure;
        }
    }

    public void discard() throws IOException {
        discard(document);
    }

    public void discard(Notebook notebook) throws IOException {
        if (!owns(notebook)) {
            return;
        }
        Files.deleteIfExists(file);
        close();
    }

    @Override
    public void close() throws IOException {
        if (owner != null) {
            try {
                Files.deleteIfExists(source);
            } finally {
                owner.close();
                owner = null;
                document = null;
            }
        }
    }
}
