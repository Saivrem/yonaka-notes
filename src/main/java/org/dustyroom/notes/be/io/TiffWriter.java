package org.dustyroom.notes.be.io;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriter;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.FileImageOutputStream;

import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

public final class TiffWriter {
    private TiffWriter() {
    }

    public static void save(BufferedImage page, Path destination) throws IOException {
        Path target = destination.toAbsolutePath();
        if (Files.exists(target) && TiffReader.hasAdditionalPages(target)) {
            throw new IOException("This TIFF contains multiple pages. Use Save As to choose a new file.");
        }

        Path staging = Files.createTempFile(target.getParent(), ".yonaka-", ".tif");
        try {
            encode(page, staging);
            Files.move(staging, target, ATOMIC_MOVE, REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(staging);
        }
    }

    private static void encode(BufferedImage page, Path staging) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("TIFF").next();
        try (FileImageOutputStream output = new FileImageOutputStream(staging.toFile())) {
            writer.setOutput(output);
            ImageWriteParam parameters = writer.getDefaultWriteParam();
            parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            parameters.setCompressionType("Deflate");
            writer.write(null, new IIOImage(page, null, null), parameters);
        } finally {
            writer.dispose();
        }
    }
}
