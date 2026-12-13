package org.dustyroom.notes.fe;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JRootPane;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.be.utils.RasterImages;
import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.Assertions;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.junit.jupiter.api.Assertions.*;

final class SaveMemoryProbe {
    static void verifyInSmallHeap(Path profile) throws Exception {
        Path output = profile.resolve("save-memory.log");
        ProcessBuilder builder = new ProcessBuilder(ProcessHandle.current().info().command().orElseThrow(),
                "-Xmx128m", "-XX:+UseG1GC", "--enable-native-access=ALL-UNNAMED", "-Djava.awt.headless=true",
                "-Duser.home=" + profile, "-Djava.io.tmpdir=" + profile, "-Djava.util.prefs.userRoot=" + profile,
                SaveMemoryProbe.class.getName());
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
            new SaveMemoryProbe().saveAndQuit();
        } catch (Throwable failure) {
            failure.printStackTrace();
            // A stranded non-daemon writer must not keep a failing probe alive.
            System.exit(1);
        }
    }

    private final CountDownLatch closed = new CountDownLatch(1);
    private final CompletableFuture<String> failure = new CompletableFuture<>();
    private final Path target = Path.of("notes.tif").toAbsolutePath();
    private PageCanvas canvas;
    private NotebookFiles files;

    private void saveAndQuit() throws Exception {
        // Three rasters fit (ink, display, pending snapshot). Paper and composite cannot both fit.
        Dimension size = ROOT.json("editor/files/large-sheet.json", Dimension.class);
        Notebook notebook = new Notebook(RasterImages.blank(size.width, size.height));
        NotebookProfile profile = new NotebookProfile(Path.of("settings.sqlite3").toAbsolutePath(), null);
        NotebookLibrary library = new NotebookLibrary(profile.recent(), null);
        Edt.run(() -> {
            canvas = new PageCanvas(notebook);
            new JRootPane().setContentPane(canvas);
            files = new NotebookFiles(canvas, profile, library, () -> null, () -> target,
                    Assertions::fail, () -> SaveDecision.DISCARD, closed::countDown);
            files.addPropertyChangeListener("saveFailure", event -> failure.complete((String) event.getNewValue()));
            drawAndPaint();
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
        assertTrue(closed.await(10, TimeUnit.SECONDS), "Quit after discarding the failed Save");
    }

    private void drawAndPaint() {
        canvas.setSize(canvas.getPreferredSize());
        Point point = new Point(30, 60);
        canvas.beginStroke(point, 1);
        canvas.endStroke(point);
        Graphics2D graphics = new BufferedImage(200, 200, BufferedImage.TYPE_INT_RGB).createGraphics();
        try {
            canvas.paint(graphics);
        } finally {
            graphics.dispose();
        }
    }
}
