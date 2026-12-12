package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;
import javax.imageio.stream.FileImageInputStream;

/** Present a selected IFD as the first image, retaining the file's absolute strip offsets. */
final class DirectoryInput extends FileImageInputStream {
    private final byte[] pointer;
    private Runnable onClose;

    DirectoryInput(Path file, long directory) throws IOException {
        this(file, directory, null);
    }

    DirectoryInput(Path file, long directory, Runnable onClose) throws IOException {
        super(file.toFile());
        try {
            if (directory == 0) {
                pointer = null;
            } else {
                ByteOrder order = super.read() == 'I' ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN;
                pointer = ByteBuffer.allocate(4).order(order).putInt((int) directory).array();
                seek(0);
            }
            this.onClose = onClose;
        } catch (IOException | RuntimeException | Error failure) {
            super.close();
            throw failure;
        }
    }

    @Override
    public int read() throws IOException {
        long position = getStreamPosition();
        int result = super.read();
        if (pointer != null && result >= 0 && position >= 4 && position < 8) {
            return Byte.toUnsignedInt(pointer[(int) position - 4]);
        }
        return result;
    }

    @Override
    public int read(byte[] bytes, int offset, int length) throws IOException {
        long position = getStreamPosition();
        int read = super.read(bytes, offset, length);
        if (pointer != null) {
            for (long pos = Math.max(4, position); pos < Math.min(8, position + read); pos++) {
                bytes[offset + (int) (pos - position)] = pointer[(int) pos - 4];
            }
        }
        return read;
    }

    @Override
    public void close() throws IOException {
        try {
            super.close();
        } finally {
            if (onClose != null) {
                onClose.run();
                onClose = null;
            }
        }
    }
}
