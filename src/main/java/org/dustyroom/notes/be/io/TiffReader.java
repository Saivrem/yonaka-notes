package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.FileImageInputStream;
import org.dustyroom.notes.be.models.Notebook;

public final class TiffReader {
    private TiffReader() {
    }

    public static Notebook open(Path path) throws IOException {
        ImageReader reader = ImageIO.getImageReadersByFormatName("TIFF").next();
        try (FileImageInputStream input = new FileImageInputStream(path.toFile())) {
            if (!reader.getOriginatingProvider().canDecodeInput(input)) {
                throw new IOException("Unrecognized TIFF header");
            }
            reader.setInput(input, true, true);
            return new Notebook(reader.read(0));
        } finally {
            reader.dispose();
        }
    }
}
