package org.dustyroom.notes.be.io;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriter;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.FileImageOutputStream;
import org.dustyroom.notes.be.models.Notebook;

import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

public final class TiffWriter {
    private TiffWriter() {
    }

    public static void save(BufferedImage page, Path destination) throws IOException {
        if (Files.exists(destination) && TiffReader.pageCount(destination) > 1) {
            throw new IOException("A single raster cannot replace a multipage notebook.");
        }
        save(new Notebook(page), destination);
    }

    public static void save(Notebook notebook, Path destination) throws IOException {
        save(notebook, destination, notebook.id());
    }

    public static void save(Notebook notebook, Path destination, UUID id) throws IOException {
        Path target = destination.toAbsolutePath();
        Path staging = Files.createTempFile(target.getParent(), ".yonaka-", ".tif");
        try {
            encode(notebook, staging, id);
            Files.move(staging, target, ATOMIC_MOVE, REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(staging);
        }
    }

    private static void encode(Notebook notebook, Path staging, UUID id) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("TIFF").next();
        try (FileImageOutputStream output = new FileImageOutputStream(staging.toFile())) {
            writer.setOutput(output);
            ImageWriteParam parameters = writer.getDefaultWriteParam();
            parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            parameters.setCompressionType("Deflate");
            writer.prepareWriteSequence(null);
            for (int index = 0; index < notebook.pageCount(); index++) {
                BufferedImage page = notebook.readPage(index);
                IIOMetadata metadata = null;
                if (index == 0) {
                    ImageTypeSpecifier type = ImageTypeSpecifier.createFromRenderedImage(page);
                    metadata = NotebookXmp.write(writer.getDefaultImageMetadata(type, parameters), id);
                }
                writer.writeToSequence(new IIOImage(page, null, metadata), parameters);
            }
            writer.endWriteSequence();
        } finally {
            writer.dispose();
        }
    }
}
