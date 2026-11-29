package org.dustyroom.notes.be.io;

import org.dustyroom.notes.be.i18n.I18n;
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
import org.dustyroom.notes.be.models.NotebookInfo;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.NotebookPaper;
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
        List<TiffLayers.Page> layout = TiffLayers.read(path);
        TiffLayers.Page first = layout.getFirst();
        Notebook notebook = new Notebook(path, layout.size(), readDirectory(path, first.ink(), 0).image());
        try (Source source = new Source(path, first.image())) {
            // Read only metadata from the primary IFD. XMP tag 700 is an extension tag.
            NotebookInfo info = source.info();
            notebook.loadInfo(info);
            UUID id = info.id();
            if (first.layered()) {
                Map<Integer, Paper> overrides = new HashMap<>();
                for (int i = 0; i < layout.size(); i++) {
                    Paper paper = layout.get(i).preset();
                    if (paper != first.notebookDefault()) {
                        overrides.put(i, paper);
                    }
                }
                notebook.loadPapers(new NotebookPaper(first.notebookDefault(), overrides));
            } else if (store != null && store.exists()) {
                UUID legacy = id == null ? store.findImport(hash(path)) : id;
                if (legacy != null) {
                    notebook.setId(legacy);
                    notebook.loadPapers(store.loadLegacy(legacy));
                }
            }
        }
        notebook.attachLayers(layout);
        notebook.select(0);
        return notebook;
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

    public record Details(NotebookInfo info, int pages) {}

    public static Details details(Path path) throws IOException {
        List<TiffLayers.Page> pages = TiffLayers.read(path);
        try (Source source = new Source(path, pages.getFirst().image())) {
            return new Details(source.info(), pages.size());
        }
    }

    public static BufferedImage cover(Path path, int size) throws IOException {
        try (FileImageInputStream input = new FileImageInputStream(path.toFile())) {
            return readDirectory(path, TiffLayers.first(input), size).image();
        }
    }

    static int pageCount(Path path) throws IOException {
        return TiffLayers.read(path).size();
    }

    public static BufferedImage read(Path path, int index, int previewSize) throws IOException {
        return readDirectory(path, TiffLayers.read(path).get(index).ink(), previewSize).image();
    }

    public record Preview(BufferedImage image, int width, int height) { }

    public static Preview readDirectory(Path path, long offset, int size) throws IOException {
        try (Source source = new Source(path, offset)) {
            return new Preview(source.read(size), source.reader.getWidth(0), source.reader.getHeight(0));
        }
    }

    private static final class Source implements AutoCloseable {
        private final FileImageInputStream input;
        private final ImageReader reader;

        Source(Path path, long offset) throws IOException {
            input = new DirectoryInput(path, offset);
            reader = ImageIO.getImageReadersByFormatName("TIFF").next();
            try {
                if (!reader.getOriginatingProvider().canDecodeInput(input)) {
                    throw new IOException(I18n.text("error.unrecognized"));
                }
                reader.setInput(input, false, false);
            } catch (IOException | RuntimeException failure) {
                close();
                throw failure;
            }
        }

        NotebookInfo info() throws IOException {
            TIFFImageReadParam params = (TIFFImageReadParam) reader.getDefaultReadParam();
            params.setReadUnknownTags(true);
            params.setSourceRegion(new java.awt.Rectangle(0, 0, 1, 1));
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
            reader.dispose();
            input.close();
        }
    }
}
