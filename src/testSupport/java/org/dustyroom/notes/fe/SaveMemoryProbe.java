package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import javax.swing.JRootPane;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.TiffWriter;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.be.utils.RasterImages;
import org.dustyroom.notes.support.editor.Edt;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.junit.jupiter.api.Assertions.*;

final class SaveMemoryProbe {
    private static final String SOURCE = "source.tif";
    private static final String IMAGE = "paper.png";

    static void verifySave(Path profile) throws Exception {
        verifyInSmallHeap(profile, "save", 128);
    }

    static void verifyAppend(Path profile, String action) throws Exception {
        // Write the real inputs before launching the memory-constrained editor.
        Dimension size = sheetSize();
        BufferedImage paper = RasterImages.filled(size.width, size.height, Color.MAGENTA);
        switch (action) {
            case "same-paper" -> {
                try (Notebook notebook = blank(size)) {
                    notebook.fitImagePaper(paper);
                    TiffWriter.save(notebook, profile.resolve(SOURCE));
                }
            }
            case "import" -> assertTrue(ImageIO.write(paper, "PNG", profile.resolve(IMAGE).toFile()));
            default -> throw new IllegalArgumentException(action);
        }
        verifyInSmallHeap(profile, action, 115);
    }

    private static Dimension sheetSize() throws Exception {
        return ROOT.json("editor/files/large-sheet.json", Dimension.class);
    }

    private static Notebook blank(Dimension size) {
        return Notebook.blank(size.width / Notebook.NEW_PAGE_DENSITY, size.height / Notebook.NEW_PAGE_DENSITY);
    }

    private static void verifyInSmallHeap(Path profile, String action, int heap) throws Exception {
        Path output = profile.resolve("save-memory.log");
        ProcessBuilder builder = new ProcessBuilder(ProcessHandle.current().info().command().orElseThrow(),
                "-Xmx" + heap + "m", "-XX:+UseG1GC", "--enable-native-access=ALL-UNNAMED", "-Djava.awt.headless=true",
                "-Duser.home=" + profile, "-Djava.io.tmpdir=" + profile, "-Djava.util.prefs.userRoot=" + profile,
                SaveMemoryProbe.class.getName(), action);
        builder.environment().put("CLASSPATH", System.getProperty("yonaka.testClasspath", System.getProperty("java.class.path")));
        Process process = builder.directory(profile.toFile()).redirectErrorStream(true).redirectOutput(output.toFile()).start();
        try {
            assertTrue(process.waitFor(45, TimeUnit.SECONDS), "Timed out waiting for the TIFF writer and Quit");
            assertEquals(0, process.exitValue(), Files.readString(output));
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly().waitFor();
            }
        }
    }

    public static void main(String[] args) {
        try {
            SaveMemoryProbe probe = new SaveMemoryProbe();
            if ("save".equals(args[0])) {
                probe.saveAndQuit();
            } else {
                probe.appendAndQuit(args[0]);
            }
            probe.assertClosed();
        } catch (Throwable failure) {
            failure.printStackTrace();
            // A stranded non-daemon writer must not keep a failing probe alive.
            System.exit(1);
        }
    }

    private final CountDownLatch closed = new CountDownLatch(1);
    private final CompletableFuture<String> failure = new CompletableFuture<>();
    private final Path target = Path.of("notes.tif").toAbsolutePath();
    private final NotebookProfile profile = new NotebookProfile(Path.of("settings.sqlite3").toAbsolutePath(), null);
    private final NotebookLibrary library = new NotebookLibrary(profile.recent(), null);
    private PageCanvas canvas;
    private NotebookFiles files;

    private void install(Notebook notebook) {
        canvas = new PageCanvas(notebook);
        new JRootPane().setContentPane(canvas);
        canvas.setSize(canvas.getPreferredSize());
        files = new NotebookFiles(canvas, profile, library, () -> null, () -> target,
                failure::complete, () -> SaveDecision.DISCARD, closed::countDown);
    }

    private void saveAndQuit() throws Exception {
        // Three rasters fit (ink, display, pending snapshot). Paper and composite cannot both fit.
        Dimension size = sheetSize();
        Notebook notebook = new Notebook(RasterImages.blank(size.width, size.height));
        Edt.run(() -> {
            install(notebook);
            files.addPropertyChangeListener("saveFailure", event -> failure.complete((String) event.getNewValue()));
            Point point = new Point(30, 60);
            canvas.beginStroke(point, 1);
            canvas.endStroke(point);
            paint();
            files.requestSave();
            assertTrue(files.getPendingPaths().contains(target), "The snapshot must fit the Save budget");
            files.requestQuit();
            assertFalse(files.isEnabled());
        });
        assertEquals(I18n.text("file.saveMemory"), failure.get(15, TimeUnit.SECONDS));
        assertTrue(Files.notExists(target));
        Edt.run(() -> {
            assertTrue(files.isEnabled() && canvas.isEnabled());
            assertTrue(files.saves.failed(target));
            assertTrue(notebook.isModified());
            assertEquals(1L, closed.getCount());
            files.discardFailedSave(target);
            files.requestQuit();
        });
    }

    private void appendAndQuit(String action) throws Exception {
        boolean samePaper = "same-paper".equals(action);
        Notebook notebook = samePaper
                ? NotebookDocuments.open(Path.of(SOURCE).toAbsolutePath(), null, profile.papers(), library.getStore())
                : blank(sheetSize());
        Edt.run(() -> {
            install(notebook);
            paint();
            if (samePaper) {
                files.appendPage(true);
            } else {
                files.appendImage(Path.of(IMAGE).toAbsolutePath());
            }
        });
        assertFalse(failure.get(15, TimeUnit.SECONDS).isBlank());
        Edt.run(() -> {
            assertTrue(files.isEnabled() && canvas.isEnabled());
            assertEquals(1, notebook.pageCount());
            assertFalse(notebook.isModified());
            files.requestQuit();
        });
    }

    private void assertClosed() throws Exception {
        assertTrue(closed.await(10, TimeUnit.SECONDS), "Quit after the failed operation");
        try (Stream<Path> entries = Files.list(profile.getDirectory())) {
            List<Path> leftovers = entries.map(Path::getFileName)
                                          .filter(name -> name.toString().startsWith("yonaka-"))
                                          .toList();
            assertEquals(List.of(), leftovers);
        }
    }

    private void paint() {
        Graphics2D graphics = new BufferedImage(200, 200, BufferedImage.TYPE_INT_RGB).createGraphics();
        try {
            canvas.paint(graphics);
        } finally {
            graphics.dispose();
        }
    }
}
