package org.dustyroom.notes.be.io;

import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Files;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import javax.imageio.plugins.tiff.TIFFImageReadParam;
import org.dustyroom.notes.be.persistence.PaperStore;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.FileImageInputStream;
import org.dustyroom.notes.be.models.Notebook;

public final class TiffReader {
    private TiffReader() {
    }

    public static Notebook open(Path path) throws IOException {
        return open(path, null);
    }

    public static Notebook open(Path path, PaperStore store) throws IOException {
        try (Source source = new Source(path, false)) {
            int count = source.reader.getNumImages(true);
            Notebook notebook = new Notebook(path, count, source.read(0, 0, true));
            UUID id = NotebookXmp.read(source.reader.getImageMetadata(0));
            if (id == null) {
                id = store == null ? UUID.randomUUID() : store.identify(hash(path));
            }
            notebook.setId(id);
            if (store != null) {
                notebook.loadPapers(store.load(id));
            }
            notebook.warmNeighbors();
            return notebook;
        }
    }

    private static String hash(Path path) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream input = new DigestInputStream(Files.newInputStream(path), digest)) {
                input.transferTo(OutputStream.nullOutputStream());
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }

    static int pageCount(Path path) throws IOException {
        try (Source source = new Source(path, true)) {
            return source.reader.getNumImages(true);
        }
    }

    public static BufferedImage read(Path path, int index, int previewSize) throws IOException {
        try (Source source = new Source(path, true)) {
            return source.read(index, previewSize, false);
        }
    }

    public record Preview(BufferedImage image, int width, int height) { }

    public static Preview preview(Path path, int index, int size) throws IOException {
        try (Source source = new Source(path, true)) {
            return new Preview(source.read(index, size, false), source.reader.getWidth(index), source.reader.getHeight(index));
        }
    }

    private static final class Source implements AutoCloseable {
        private final FileImageInputStream input;
        private final ImageReader reader;

        Source(Path path, boolean ignoreMetadata) throws IOException {
            input = new FileImageInputStream(path.toFile());
            reader = ImageIO.getImageReadersByFormatName("TIFF").next();
            try {
                if (!reader.getOriginatingProvider().canDecodeInput(input)) {
                    throw new IOException("Unrecognized TIFF header");
                }
                reader.setInput(input, false, ignoreMetadata);
            } catch (IOException | RuntimeException failure) {
                close();
                throw failure;
            }
        }

        BufferedImage read(int index, int previewSize, boolean includeXmp) throws IOException {
            TIFFImageReadParam params = (TIFFImageReadParam) reader.getDefaultReadParam();
            if (includeXmp) {
                params.setReadUnknownTags(true);
            }
            if (previewSize > 0) {
                int longest = Math.max(reader.getWidth(index), reader.getHeight(index));
                int step = Math.max(1, Math.ceilDiv(longest, previewSize));
                params.setSourceSubsampling(step, step, 0, 0);
            }

            BufferedImage image = reader.read(index, params);
            if (image.getColorModel() instanceof IndexColorModel palette) {
                return palette.convertToIntDiscrete(image.getRaster(), false);
            }
            return image;
        }

        @Override
        public void close() throws IOException {
            reader.dispose();
            input.close();
        }
    }
}
