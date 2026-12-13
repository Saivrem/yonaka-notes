package org.dustyroom.notes.fe;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.persistence.NotebookDraft;
import org.dustyroom.notes.be.persistence.RecentNotebook;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.editor.Edt;
import org.dustyroom.notes.support.notebook.RasterChecks;
import org.dustyroom.notes.support.persistence.DestinationFiles;
import org.dustyroom.notes.support.persistence.SettingsFixture;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.dustyroom.notes.support.editor.EditorComponents.button;
import static org.dustyroom.notes.support.editor.EditorComponents.find;
import static org.dustyroom.notes.support.editor.EditorComponents.findLabel;
import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
final class StartupSteps {
    private final FileSession editor;
    private final List<Path> opened = new ArrayList<>();
    private List<Path> requested;
    private boolean libraryOnStart;
    private UUID positionedNotebook;

    void openThroughDirectoryAlias(String layout, String target, String alias) throws Exception {
        DestinationFiles files = new DestinationFiles(editor.directory, target, alias);
        files.prepare(layout);
        Path original = ROOT.copy("home/red-ink.tif", files.getTarget());
        requested = List.of(original.toRealPath());
        start(new StartupFiles(files.getRequested().toString()));
        FileSession.until("Opening the requested path", () -> !opened.isEmpty() && editor.files.isEnabled());
        assertDisplayedPage("home/red-ink.tif");
        editor.page = Edt.call(() -> find(editor.root, PageCanvas.class));
    }

    void assertOnlyOpenedFileChanged() throws Exception {
        Edt.run(editor.files::requestQuit);
        editor.awaitQuit();
        ROOT.assertBytes("home/blue-ink.tif", editor.path("requested.tif"));
        try (Notebook saved = TiffReader.open(requested.getFirst())) {
            int[] ink = RasterChecks.pixels(saved.getPage());
            assertArrayEquals(new int[ink.length], ink);
        }
        List<Path> recent = editor.files.profile.recent().entries()
                                               .stream()
                                               .map(RecentNotebook::getPath)
                                               .toList();
        assertEquals(requested, recent);
    }

    void launch(String scenario) throws Exception {
        requested = requestedPaths(scenario);
        String[] arguments = requested.stream()
                                      .map(Path::toString)
                                      .toArray(String[]::new);
        start(new StartupFiles(arguments));
    }

    void launchWithFinderRequests() throws Exception {
        requested = requestedPaths("queue");
        StartupFiles finder = new StartupFiles();
        finder.accept(requested.getFirst());
        start(finder);
        FileSession.until("Early Finder file open", () -> opened.size() == 1 && editor.files.isEnabled());
        assertDisplayedPage("home/red-ink.tif");
        finder.accept(requested.getLast());
    }

    void launchWithReservedFileFirst() throws Exception {
        ROOT.copy("home/red-ink.tif", editor.path("draft-source.tif"));
        launch("reserved-first");
    }

    void launchAtSavedPage() throws Exception {
        Path original = ROOT.copy("pages/multipage/source.tif", editor.path("original.tif"));
        try (Notebook notebook = TiffReader.open(original)) {
            NotebookDocuments.save(notebook, editor.path("position.tif"), true);
            positionedNotebook = notebook.getId();
        }
        RecentNotebooks history = new RecentNotebooks(editor.path("home.sqlite3"));
        history.savePage(positionedNotebook, 1);
        launch("saved-page");
    }

    private List<Path> requestedPaths(String scenario) throws Exception {
        return ROOT.jsonListMap("editor/startup/requests.json", String.class)
                   .get(scenario)
                   .stream()
                   .map(editor::path)
                   .toList();
    }

    private void start(StartupFiles launchFiles) throws Exception {
        prepareFiles();
        Edt.run(() -> {
            NotebookScreens screens = install(appearance());
            editor.start(screens, launchFiles);
            libraryOnStart = find(editor.root, HomePanel.class) != null;
        });
    }

    private void prepareFiles() throws IOException {
        Map<String, String> files = ROOT.jsonMap("editor/startup/files.json", String.class);
        for (Map.Entry<String, String> file : files.entrySet()) {
            Path path = editor.path(file.getKey());
            Files.createDirectories(path.getParent());
            ROOT.copy(file.getValue(), path);
        }
    }

    private Appearance appearance() {
        Appearance appearance = editor.base.createAppearance();
        appearance.profile.getPreferences().put("notebookFolder", editor.path("library").toString());
        return appearance;
    }

    private NotebookScreens install(Appearance appearance) {
        NotebookScreens screens = editor.installApplication(appearance, appearance.profile.recent());
        editor.files.addPropertyChangeListener("documentOpened",
                event -> opened.add(((NotebookDocument) event.getNewValue()).getPath()));
        return screens;
    }

    void assertLibraryLoadsBeforeWindowCreation() throws Exception {
        prepareFiles();
        Appearance appearance = Edt.call(this::appearance);
        try (NotebookLibrary library = new NotebookLibrary(appearance.profile.recent(), appearance.profile.getPreferences());
             NotebookDraft draft = new NotebookDraft(editor.directory)) {
            NotebookLaunch launch = new NotebookLaunch(draft, library, appearance.profile.papers(), new StartupFiles());
            assertNull(launch.getResult().get(10, TimeUnit.SECONDS));
            assertNotNull(launch.getListing(), "Startup scheduled the library read");
            List<Path> paths = launch.getListing().get(10, TimeUnit.SECONDS)
                                     .stream()
                                     .map(RecentNotebook::getPath)
                                     .toList();
            assertEquals(List.of(editor.path("library/shelved.tif")), paths);
            assertNull(editor.root);
        }
    }

    void launchAfterDisconnectingTheSource() throws Exception {
        prepareFiles();
        requested = requestedPaths("direct");
        Path source = requested.getFirst();
        StartupFiles requests = new StartupFiles(source.toString());
        NotebookScreens screens = Edt.call(() -> install(appearance()));
        NotebookLaunch launch = new NotebookLaunch(new NotebookDraft(editor.directory), editor.files.library,
                editor.files.papers, requests);
        try {
            assertNotNull(launch.getResult().get(10, TimeUnit.SECONDS));
            assertNull(launch.getListing());
            Files.move(source, editor.path("disconnected.tif"));
        } finally {
            // The normal window takes ownership of the decoded notebook, even if preparation fails.
            Edt.run(() -> {
                screens.start(launch, requests);
                libraryOnStart = find(editor.root, HomePanel.class) != null;
            });
        }
    }

    void returnAfterHistoryUpdate() throws Exception {
        assertDirectOpen();
        // The worker posts the history result to the EDT before accepting the next operation.
        editor.files.library.submit(() -> null).get(10, TimeUnit.SECONDS);
        Edt.run(() -> button(editor.root, "← Home").doClick(0));
    }

    void assertMissingSourceNotice() throws Exception {
        assertLibraryCard();
        IOException missing = assertThrows(IOException.class, () -> TiffReader.details(requested.getFirst()));
        String message = I18n.text("home.error", missing.getMessage());
        Edt.run(() -> {
            HomePanel home = find(editor.root, HomePanel.class);
            assertNotNull(findLabel(home, message), message);
            assertNull(editor.error);
        });
    }

    void assertLibraryCard() throws Exception {
        FileSession.until("Shelf notebook available on Home", () -> {
            HomePanel home = find(editor.root, HomePanel.class);
            return home != null && home.isVisible() && button(home, "shelved.tif") != null && editor.files.isEnabled();
        });
    }

    void assertLibraryWithoutEditor() throws Exception {
        assertLibraryCard();
        Edt.run(() -> {
            assertNull(find(editor.root, PageCanvas.class));
            assertNull(find(editor.root, PenToolbar.class));
            assertNull(find(editor.root, PageSidebar.class));
        });
    }

    void assertAllRequestsOpened() throws Exception {
        FileSession.until("All startup files opened", () -> opened.size() >= requested.size() && editor.files.isEnabled());
        assertEquals(requested, Edt.call(() -> List.copyOf(opened)));
        assertDisplayedPage("home/blue-ink.tif");
        assertNull(editor.error);
        assertEquals(0, editor.openDialogs);
    }

    void assertReservedPathRejectedAndNextFileOpened() throws Exception {
        Path valid = requested.getLast();
        FileSession.until("Next file after reserved path", () -> opened.contains(valid) && editor.files.isEnabled());
        String expected = I18n.text("file.failure", I18n.text("op.open"), requested.getFirst().getFileName(),
                I18n.text("draft.reserved"));
        assertEquals(expected, editor.error);
        assertEquals(1, editor.errors);
        assertEquals(List.of(valid), Edt.call(() -> List.copyOf(opened)));
        assertDisplayedPage("home/blue-ink.tif");
    }

    void assertSavedPageDisplayed() throws Exception {
        FileSession.until("Notebook with a saved page opened", () -> !opened.isEmpty() && editor.files.isEnabled());
        Edt.run(() -> {
            assertEquals(requested, opened);
            PageCanvas canvas = find(editor.root, PageCanvas.class);
            assertEquals(positionedNotebook, canvas.getNotebook().getId());
            assertEquals(1, canvas.getNotebook().currentIndex());
            assertNull(find(editor.root, HomePanel.class));
        });
        assertDisplayedPage("pages/multipage/page-1.png");
    }

    void assertDirectOpen() throws Exception {
        assertAllRequestsOpened();
        assertFalse(libraryOnStart);
        assertNull(Edt.call(() -> find(editor.root, HomePanel.class)));
    }

    void quitAndCheckIndex() throws Exception {
        Edt.run(editor.files::requestQuit);
        editor.awaitQuit();
        SettingsFixture settings = new SettingsFixture(editor.files.profile);
        assertEquals(List.of("requested.tif"), settings.recentPaths());
    }

    void returnFromRequestedNotebook() throws Exception {
        assertAllRequestsOpened();
        Edt.run(() -> button(editor.root, "← Home").doClick(0));
    }

    void assertOpenError() throws Exception {
        FileSession.until("Direct file error", () -> editor.error != null);
        editor.assertErrorContains("missing.tif");
    }

    void assertRecoveredDraftAfterCancel() throws Exception {
        FileSession.until("Cancel after restoring draft", () -> editor.prompts == 1 && editor.files.isEnabled());
        Edt.run(() -> {
            assertEquals(1, opened.size());
            assertNull(opened.getFirst());
            assertNull(find(editor.root, HomePanel.class));
        });
        assertDisplayedPage("home/red-ink.tif");
    }

    private void assertDisplayedPage(String fixture) throws Exception {
        BufferedImage expected = ROOT.image(fixture);
        Edt.run(() -> {
            PageCanvas canvas = find(editor.root, PageCanvas.class);
            assertNotNull(canvas);
            RasterChecks.assertPixels(expected, canvas.page(), fixture);
        });
    }
}
