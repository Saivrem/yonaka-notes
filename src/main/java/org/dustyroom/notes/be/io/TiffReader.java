package org.dustyroom.notes.be.io;

import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageReadParam;
import javax.imageio.stream.FileImageInputStream;
import org.dustyroom.notes.be.models.Notebook;

public final class TiffReader {
    private TiffReader() {
    }

    public static Notebook open(Path path) throws IOException {
        try (Source source = new Source(path)) {
            int count = source.reader.getNumImages(true);
            Notebook notebook = new Notebook(path, count, source.read(0, 0));
            notebook.warmNeighbors();
            return notebook;
        }
    }

    static int pageCount(Path path) throws IOException {
        try (Source source = new Source(path)) {
            return source.reader.getNumImages(true);
        }
    }

    public static BufferedImage read(Path path, int index, int previewSize) throws IOException {
        try (Source source = new Source(path)) {
            return source.read(index, previewSize);
        }
    }

    private static final class Source implements AutoCloseable {
        private final FileImageInputStream input;
        private final ImageReader reader;

        Source(Path path) throws IOException {
            input = new FileImageInputStream(path.toFile());
            reader = ImageIO.getImageReadersByFormatName("TIFF").next();
            try {
                if (!reader.getOriginatingProvider().canDecodeInput(input)) {
                    throw new IOException("Unrecognized TIFF header");
                }
                reader.setInput(input, false, true);
            } catch (IOException | RuntimeException failure) {
                close();
                throw failure;
            }
        }

        BufferedImage read(int index, int previewSize) throws IOException {
            ImageReadParam params = reader.getDefaultReadParam();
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
