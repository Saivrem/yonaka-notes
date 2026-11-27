package org.dustyroom.notes.be.io;

import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.FileImageInputStream;
import org.dustyroom.notes.be.models.Notebook;

public final class TiffReader {
    private TiffReader() {
    }

    static boolean hasAdditionalPages(Path path) throws IOException {
        ImageReader reader = ImageIO.getImageReadersByFormatName("TIFF").next();
        try (FileImageInputStream input = new FileImageInputStream(path.toFile())) {
            reader.setInput(input);
            return reader.getNumImages(true) > 1;
        } finally {
            reader.dispose();
        }
    }

    public static Notebook open(Path path) throws IOException {
        ImageReader reader = ImageIO.getImageReadersByFormatName("TIFF").next();
        try (FileImageInputStream input = new FileImageInputStream(path.toFile())) {
            if (!reader.getOriginatingProvider().canDecodeInput(input)) {
                throw new IOException("Unrecognized TIFF header");
            }
            reader.setInput(input, true, true);
            BufferedImage page = reader.read(0);
            if (page.getColorModel() instanceof IndexColorModel palette) {
                page = palette.convertToIntDiscrete(page.getRaster(), false);
            }
            return new Notebook(page);
        } finally {
            reader.dispose();
        }
    }
}
