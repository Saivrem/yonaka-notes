import java.awt.Point;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.UUID;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.lecturestudio.stylus.StylusManager;

public class PackageSmoke {
    public static void main(String[] args) throws Exception {
        Path work = Files.createDirectories(Path.of(args[0]));
        System.setProperty("org.sqlite.tmpdir", work.toString());
        for (String language : new String[]{"en-US", "ru-RU", "ja-JP"}) {
            I18n.select(language);
            if (!language.equals(I18n.language().getId()) || I18n.text("menu.page").isBlank()) {
                throw new IllegalStateException("Missing packaged language " + language);
            }
        }
        DriverManager.getDriver("jdbc:sqlite:");
        PaperStore store = new PaperStore(work.resolve("paper.db"));
        UUID id = UUID.randomUUID();
        store.set(id, 0, Paper.GRID);
        if (store.load(id).getOverrides().get(0) != Paper.GRID) {
            throw new IllegalStateException("Packaged SQLite failed");
        }
        if (Boolean.parseBoolean(args[1])) {
            verifyStylus(work);
        }
        Path file = work.resolve("sample.tif");
        try (Notebook book = Notebook.blank(32, 32)) {
            Point point = new Point(10, 10);
            book.draw(point, point, 3);
            NotebookDocuments.save(book, file, true);
            try (Notebook reopened = TiffReader.open(file)) {
                if (reopened.getPage().getRGB(10, 10) != book.getPage().getRGB(10, 10)) {
                    throw new IllegalStateException("Packaged TIFF round trip failed");
                }
            }
        }
        System.out.println("Verified bundled catalogs, SQLite, TIFF and available native libraries.");
    }

    private static void verifyStylus(Path work) throws Exception {
        String nativeName = System.mapLibraryName("stylus");
        try (InputStream input = StylusManager.class.getResourceAsStream("/" + nativeName)) {
            if (input == null) {
                throw new IllegalStateException("Missing " + nativeName);
            }
            Path nativeFile = Files.createTempFile(work, "stylus-", nativeName);
            Files.copy(input, nativeFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            System.loadLibrary("jawt");
            System.load(nativeFile.toAbsolutePath().toString());
            nativeFile.toFile().deleteOnExit();
        }
    }
}
