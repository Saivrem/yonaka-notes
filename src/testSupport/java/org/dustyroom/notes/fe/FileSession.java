package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeListener;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JMenuItem;
import javax.swing.JRootPane;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.persistence.NotebookDraft;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.be.services.NotebookFactory;
import org.dustyroom.notes.be.utils.RasterImages;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.editor.Edt;
import org.dustyroom.notes.support.notebook.RasterChecks;
import org.junit.jupiter.api.function.Executable;

import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
class FileSession implements AutoCloseable {
    final EditorTestBase base;
    final Path directory;
    JRootPane root;
    NotebookFiles files;
    PageCanvas page;
    Path source;
    Path destination;
    private final Map<String, Path> failedSaves = new HashMap<>();
    String error;
    int errors;
    int prompts;
    int openDialogs;
    int saveDialogs;
    Path replacementPrompt;
    boolean replaceExisting = true;
    Runnable duringSaveDialog;
    SaveDecision decision = SaveDecision.CANCEL;
    boolean repeatQuit;
    private boolean disabledForTest;
    CountDownLatch quit = new CountDownLatch(1);

    void launch() throws Exception {
        Edt.run(() -> install(null));
    }

    void launchWithOneSnapshotBudget() throws Exception {
        Edt.run(() -> {
            Appearance appearance = base.createAppearance();
            NotebookLibrary library = new NotebookLibrary(appearance.profile.recent(), appearance.profile.getPreferences());
            Notebook notebook = NotebookFactory.createBlank();
            long onePage = RasterImages.pixelBytes(notebook.getPage());
            page = new PageCanvas(notebook);
            root = new JRootPane();
            root.setContentPane(page);
            files = new NotebookFiles(page, appearance.profile, library, this::chooseOpen, this::chooseSave,
                    this::reportError, this::confirm, quit::countDown, onePage);
            trackFailures();
        });
    }

    void install(RecentNotebooks history) {
        Appearance appearance = base.createAppearance();
        RecentNotebooks recent = history == null ? appearance.profile.recent() : history;
        installApplication(appearance, recent).showEditor();
        attachPage();
    }

    void attachPage() {
        page = EditorComponents.find(root, PageCanvas.class);
        page.setSize(page.getPreferredSize());
    }

    NotebookScreens installApplication(Appearance appearance, RecentNotebooks recent) {
        return installApplication(appearance, new NotebookLibrary(recent, appearance.profile.getPreferences()));
    }

    NotebookScreens installApplication(Appearance appearance, NotebookLibrary library) {
        root = new JRootPane();
        quit = new CountDownLatch(1);
        NotebookScreens screens = new NotebookScreens(root, appearance, library,
                this::chooseOpen, this::chooseSave, this::reportError, this::confirm, quit::countDown, this::reportError);
        files = screens.getFiles();
        trackFailures();
        return screens;
    }

    private void trackFailures() {
        files.setConfirmReplacement(path -> {
            replacementPrompt = path;
            return replaceExisting;
        });
        files.addPropertyChangeListener("saveFailure", event -> {
            Path path = (Path) event.getOldValue();
            if (event.getNewValue() == null) {
                failedSaves.remove(path.toString());
            } else {
                failedSaves.put(path.toString(), path);
                Throwable failure = (Throwable) event.getNewValue();
                reportError(I18n.text("file.failure", I18n.text("op.save"), path.getFileName(), failure.getLocalizedMessage()));
            }
        });
    }

    void start(NotebookScreens screens, StartupFiles requests) {
        NotebookDraft draft = new NotebookDraft(directory);
        screens.start(new NotebookLaunch(draft, files.library, files.papers, requests), requests);
    }

    void startDraft(NotebookDraft draft) {
        files.profile.getPreferences().put("notebookFolder", path("library").toString());
        NotebookLaunch launch = new NotebookLaunch(draft, files.library, files.papers, new StartupFiles());
        files.startLaunch(launch, () -> {});
    }

    private void reportError(String message) {
        error = message;
        errors++;
    }

    private Path chooseOpen() {
        openDialogs++;
        return source;
    }

    private Path chooseSave() {
        saveDialogs++;
        if (duringSaveDialog != null) {
            Runnable action = duringSaveDialog;
            duringSaveDialog = null;
            action.run();
        }
        return destination;
    }

    private SaveDecision confirm() {
        prompts++;
        if (repeatQuit) {
            repeatQuit = false;
            files.requestQuit();
        }
        return decision;
    }

    Path path(String name) {
        return directory.resolve(name);
    }

    void chooseSource(String filename) {
        source = filename == null ? null : path(filename);
    }

    void chooseDestination(String filename) {
        destination = filename == null ? null : path(filename);
    }

    void clickFile(int index, String label) {
        JMenuItem item = files.getItem(index);
        assertEquals(label, item.getText());
        runWithChooser(() -> item.doClick(0));
    }

    void runWithChooser(Runnable action) {
        int dialogs = saveDialogs;
        action.run();
        if (dialogs != saveDialogs) {
            awaitDestination(files);
        }
    }

    void requestSave() {
        runWithChooser(files::requestSave);
    }

    static void awaitDestination(NotebookFiles files) {
        if (files.isEnabled()) {
            return;
        }
        CompletableFuture<Void> ready = new CompletableFuture<>();
        PropertyChangeListener listener = event -> {
            if (files.isEnabled()) {
                ready.complete(null);
            }
        };
        files.addPropertyChangeListener("enabled", listener);
        try {
            Edt.await(ready);
        } finally {
            files.removePropertyChangeListener("enabled", listener);
        }
    }

    void open() throws Exception {
        int before = errors;
        Notebook original = Edt.call(page::getNotebook);
        Edt.run(() -> clickFile(1, "Open…"));
        until("Open settled", () -> files.isEnabled() && (page.getNotebook() != original || errors > before));
    }

    void awaitWriter() throws Exception {
        files.saves.writer.submit(() -> {}).get(10, TimeUnit.SECONDS);
    }

    void awaitSaves() throws Exception {
        until("All saves published", () -> files.getPendingPaths().isEmpty());
    }

    CompletableFuture<Void> pauseWriter() {
        CompletableFuture<Void> resume = new CompletableFuture<>();
        files.saves.writer.execute(resume::join);
        return resume;
    }

    void withWriterPaused(Executable command) throws Exception {
        CompletableFuture<Void> resume = pauseWriter();
        try {
            Edt.run(command);
        } finally {
            resume.complete(null);
        }
    }

    void save() throws Exception {
        saving(() -> clickFile(2, "Save"));
    }

    void saveAs() throws Exception {
        saving(() -> clickFile(3, "Save As…"));
    }

    void saving(Runnable command) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        PropertyChangeListener listener = event -> {
            String property = event.getPropertyName();
            if (property.equals("documentOpened") || property.equals("documentSaved")
                    || property.equals("saveFailure") && event.getNewValue() != null) {
                done.countDown();
            }
        };
        try {
            Edt.run(() -> {
                files.addPropertyChangeListener(listener);
                runWithChooser(command);
                assertTrue(files.isEnabled(), "Editor remains available during TIFF writing");
            });
            assertTrue(done.await(10, TimeUnit.SECONDS), "Save did not settle");
        } finally {
            Edt.run(() -> files.removePropertyChangeListener(listener));
        }
    }

    void busy(Runnable command) throws Exception {
        busy(command, false);
    }

    void busy(Runnable command, boolean quitWhileBusy) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        PropertyChangeListener listener = event -> {
            if (files.isEnabled()) {
                done.countDown();
            }
        };
        try {
            Edt.run(() -> {
                files.addPropertyChangeListener("enabled", listener);
                command.run();
                assertFalse(files.isEnabled());
                if (quitWhileBusy) {
                    files.requestQuit();
                    assertEquals(1L, quit.getCount());
                }
            });
            assertTrue(done.await(10, TimeUnit.SECONDS), "Editor command did not finish");
        } finally {
            Edt.run(() -> files.removePropertyChangeListener("enabled", listener));
        }
    }

    void drawDot(int x, int y) throws Exception {
        Edt.run(() -> {
            page.setSize(page.getPreferredSize());
            for (int type : new int[]{MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED}) {
                page.dispatchEvent(new MouseEvent(page, type, 0, 0, x, y, 1, false, MouseEvent.BUTTON1));
            }
        });
    }

    void launchWithInk() throws Exception {
        launch();
        drawDot(3, 4);
    }

    void assertInk(int expected, boolean modified) throws Exception {
        Edt.run(() -> {
            assertEquals(expected, page.page().getRGB(6, 8));
            assertEquals(modified, page.getNotebook().isModified());
        });
    }

    void assertSavedInk(int[] expected) throws Exception {
        try (Notebook saved = TiffReader.open(destination)) {
            assertArrayEquals(expected, RasterChecks.pixels(saved.getPage()));
        }
    }

    void assertSavedInk() throws Exception {
        try (Notebook saved = TiffReader.open(destination)) {
            assertEquals(Color.BLACK.getRGB(), saved.getPage().getRGB(6, 8));
        }
    }

    void assertErrorContains(String fragment) {
        assertNotNull(error);
        assertTrue(error.contains(fragment), error);
    }

    static void until(String description, Callable<Boolean> condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!Edt.call(condition)) {
            assertTrue(System.nanoTime() < deadline, description);
            Thread.sleep(20);
        }
    }

    void awaitQuit() throws InterruptedException {
        assertTrue(quit.await(10, TimeUnit.SECONDS), "Quit callback");
    }

    void disableCommands() throws Exception {
        Edt.run(() -> {
            files.setEnabled(false);
            disabledForTest = true;
        });
    }

    @Override
    public void close() throws Exception {
        if (files != null && quit.getCount() != 0) {
            if (disabledForTest) {
                Edt.run(() -> files.setEnabled(true));
            }
            until("Editor ready for quit", () -> files.isEnabled() || quit.getCount() == 0);
            if (quit.getCount() == 0) {
                return;
            }
            Edt.run(() -> {
                List.copyOf(failedSaves.values()).forEach(files::discardFailedSave);
                decision = SaveDecision.DISCARD;
                files.requestQuit();
            });
            awaitQuit();
        }
    }
}
