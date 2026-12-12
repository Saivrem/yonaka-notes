package org.dustyroom.notes.be.io;

import java.awt.image.BufferedImage;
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
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.models.NotebookInfo;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.NotebookPaper;
import org.dustyroom.notes.be.persistence.PaperStore;
import javax.imageio.stream.FileImageInputStream;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.StoredPage;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class TiffReader {
    public static Notebook open(Path path) throws IOException {
        return open(path, null);
    }

    public static Notebook open(Path path, PaperStore store) throws IOException {
        List<TiffPage> layout = TiffLayers.read(path);
        TiffPage first = layout.getFirst();
        Notebook notebook = new Notebook(path, layout.size(), readDirectory(path, first.getInk(), 0).getImage());
        try (TiffSource source = new TiffSource(path, first.getImage())) {
            // Read only metadata from the primary IFD. XMP tag 700 is an extension tag.
            NotebookInfo info = source.readInfo();
            notebook.loadInfo(info);
            UUID id = info.getId();
            if (first.isLayered()) {
                Map<Integer, Paper> overrides = new HashMap<>();
                for (int i = 0; i < layout.size(); i++) {
                    Paper paper = layout.get(i).getPreset();
                    if (paper != first.getNotebookDefault()) {
                        overrides.put(i, paper);
                    }
                }
                notebook.loadPapers(new NotebookPaper(first.getNotebookDefault(), overrides));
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

    public static TiffDetails details(Path path) throws IOException {
        List<TiffPage> pages = TiffLayers.read(path);
        try (TiffSource source = new TiffSource(path, pages.getFirst().getImage())) {
            return new TiffDetails(source.readInfo(), pages.size());
        }
    }

    public static BufferedImage cover(Path path, int size) throws IOException {
        try (FileImageInputStream input = new FileImageInputStream(path.toFile())) {
            return readDirectory(path, TiffLayers.first(input), size).getImage();
        }
    }

    static int pageCount(Path path) throws IOException {
        return TiffLayers.read(path).size();
    }

    public static BufferedImage read(Path path, int index, int previewSize) throws IOException {
        return readDirectory(path, TiffLayers.read(path).get(index).getInk(), previewSize).getImage();
    }

    public static TiffPreview readDirectory(StoredPage page, int size) throws IOException {
        try (TiffSource source = new TiffSource(page.open(page.getOffset()))) {
            return source.preview(size);
        }
    }

    public static TiffPreview readDirectory(Path path, long offset, int size) throws IOException {
        try (TiffSource source = new TiffSource(path, offset)) {
            return source.preview(size);
        }
    }
}
