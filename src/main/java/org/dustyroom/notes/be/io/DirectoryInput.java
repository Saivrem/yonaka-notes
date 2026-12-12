package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.util.Objects;
import javax.imageio.stream.ImageInputStreamImpl;

/** Independent cursor over TIFF bytes. Optionally present one IFD as the first image. */
final class DirectoryInput extends ImageInputStreamImpl {
    private final byte[] bytes;
    private final FileChannel channel;
    private final Runnable onClose;
    private final boolean ownsChannel;
    private final long size;
    private final byte[] pointer;
    private final byte[] single = new byte[1];

    DirectoryInput(Path file, long directory) throws IOException {
        this(null, FileChannel.open(file), true, directory, null);
    }

    DirectoryInput(byte[] bytes, FileChannel channel, boolean ownsChannel, long directory, Runnable onClose)
            throws IOException {
        this.bytes = bytes;
        this.channel = channel;
        this.ownsChannel = ownsChannel;
        this.onClose = onClose;
        try {
            size = bytes != null ? bytes.length : channel.size();
            if (directory == 0) {
                pointer = null;
            } else {
                int first = size == 0 ? -1 : readAt(0, single, 0, 1);
                ByteOrder order = first == 1 && single[0] == 'I' ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN;
                pointer = ByteBuffer.allocate(4).order(order).putInt((int) directory).array();
            }
        } catch (IOException | RuntimeException | Error failure) {
            if (ownsChannel) {
                channel.close();
            }
            throw failure;
        }
    }

    @Override
    public int read() throws IOException {
        return read(single, 0, 1) < 0 ? -1 : Byte.toUnsignedInt(single[0]);
    }

    @Override
    public int read(byte[] out, int offset, int length) throws IOException {
        checkClosed();
        Objects.checkFromIndexSize(offset, length, out.length);
        bitOffset = 0;
        if (length == 0) {
            return 0;
        }
        if (streamPos >= size) {
            return -1;
        }

        int count = readAt(streamPos, out, offset, (int) Math.min(length, size - streamPos));
        if (count > 0) {
            if (pointer != null) {
                for (long pos = Math.max(4, streamPos); pos < Math.min(8, streamPos + count); pos++) {
                    out[offset + (int) (pos - streamPos)] = pointer[(int) pos - 4];
                }
            }
            streamPos += count;
        }
        return count;
    }

    private int readAt(long position, byte[] out, int offset, int length) throws IOException {
        if (bytes != null) {
            System.arraycopy(bytes, (int) position, out, offset, length);
            return length;
        }
        return channel.read(ByteBuffer.wrap(out, offset, length), position);
    }

    @Override
    public long length() {
        return size;
    }

    @Override
    public void close() throws IOException {
        super.close();
        try {
            if (ownsChannel) {
                channel.close();
            }
        } finally {
            if (onClose != null) {
                onClose.run();
            }
        }
    }
}
