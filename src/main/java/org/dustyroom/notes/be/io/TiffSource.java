package org.dustyroom.notes.be.io;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.plugins.tiff.TIFFImageReadParam;
import javax.imageio.plugins.tiff.TIFFDirectory;
import javax.imageio.stream.ImageInputStream;
import org.dustyroom.notes.be.i18n.LocalizedIOException;
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.models.StoredPage;

final class TiffSource implements AutoCloseable {
    private final ImageInputStream input;
    private final ImageReader reader;

    TiffSource(Path path, long offset) throws IOException {
        this(new DirectoryInput(path, offset));
    }

    TiffSource(StoredPage page) throws IOException {
        this(page.open(page.getOffset()));
    }

    TiffSource(ImageInputStream input) throws IOException {
        this.input = input;
        ImageReader decoder = null;
        try {
            decoder = ImageIO.getImageReadersByFormatName("TIFF").next();
            if (!decoder.getOriginatingProvider().canDecodeInput(input)) {
                throw new LocalizedIOException("error.unrecognized");
            }
            decoder.setInput(input, false, false);
            reader = decoder;
        } catch (IOException | RuntimeException | Error failure) {
            try (input) {
                if (decoder != null) {
                    decoder.dispose();
                }
                throw failure;
            }
        }
    }

    TIFFDirectory metadata() throws IOException {
        return TIFFDirectory.createFromMetadata(reader.getImageMetadata(0));
    }

    NotebookInfo readInfo() throws IOException {
        TIFFImageReadParam params = (TIFFImageReadParam) reader.getDefaultReadParam();
        params.setReadUnknownTags(true);
        params.setSourceRegion(new Rectangle(0, 0, 1, 1));
        reader.read(0, params);
        return NotebookXmp.read(reader.getImageMetadata(0));
    }

    BufferedImage read(int previewSize) throws IOException {
        TIFFImageReadParam params = (TIFFImageReadParam) reader.getDefaultReadParam();
        if (previewSize > 0) {
            int longest = Math.max(reader.getWidth(0), reader.getHeight(0));
            int step = Math.max(1, Math.ceilDiv(longest, previewSize));
            params.setSourceSubsampling(step, step, 0, 0);
        }

        BufferedImage image = reader.read(0, params);
        if (image.getColorModel() instanceof IndexColorModel palette) {
            return palette.convertToIntDiscrete(image.getRaster(), false);
        }
        return image;
    }

    @Override
    public void close() throws IOException {
        try (input) {
            reader.dispose();
        }
    }
}
