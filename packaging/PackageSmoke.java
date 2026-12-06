import java.awt.Point;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.UUID;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.be.persistence.RecentNotebook;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.be.services.NotebookDocuments;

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
        switch (args[1]) {
            case "jpen" -> verifyJPen();
            case "stylus" -> verifyStylus(work);
            case "mouse" -> { }
            default -> throw new IllegalArgumentException("Unknown pen backend " + args[1]);
        }
        Path file = work.resolve("sample.tif");
        try (Notebook book = Notebook.blank(32, 32)) {
            Point point = new Point(10, 10);
            book.draw(point, point, 3);
            book.append();
            book.select(0);
            NotebookDocuments.save(book, file, true);
            try (Notebook reopened = TiffReader.open(file)) {
                if (reopened.getPage().getRGB(10, 10) != book.getPage().getRGB(10, 10)) {
                    throw new IllegalStateException("Packaged TIFF round trip failed");
                }
                verifyRecent(work, file, reopened.getId());
            }
        }
        System.out.println("Verified bundled catalogs, SQLite, TIFF and available native libraries.");
    }

    private static void verifyRecent(Path work, Path file, UUID id) throws IOException {
        Path database = work.resolve("home.sqlite3");
        RecentNotebooks recent = new RecentNotebooks(database);
        recent.remember(file, id, true);
        recent.savePage(id, 0);
        recent.savePage(id, 1);
        RecentNotebooks reopened = new RecentNotebooks(database);
        List<RecentNotebook> entries = reopened.entries();
        if (entries.isEmpty()) {
            throw new IllegalStateException("Packaged history is empty");
        }
        RecentNotebook first = entries.getFirst();
        if (!file.toAbsolutePath().equals(first.getPath()) || !id.equals(first.getId()) || reopened.savedPage(id) != 1) {
            throw new IllegalStateException("Packaged recent notebook or saved position failed");
        }
    }

    private static void verifyJPen() throws ReflectiveOperationException {
        Class<?> provider = Class.forName("jpen.provider.osx.CocoaProvider$Constructor");
        Object constructor = provider.getConstructor().newInstance();
        int build = (int) provider.getMethod("getNativeBuild").invoke(constructor);
        if (build != 201) {
            throw new IllegalStateException("Expected Cocoa JNI build 201, got " + build);
        }
        System.out.println("Loaded packaged JPen Cocoa JNI build " + build);
    }

    private static void verifyStylus(Path work) throws Exception {
        String nativeName = System.mapLibraryName("stylus");
        try (InputStream input = PackageSmoke.class.getResourceAsStream("/" + nativeName)) {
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
