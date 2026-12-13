package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.awt.image.MultiResolutionImage;
import java.beans.PropertyChangeListener;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.IntStream;
import javax.swing.ImageIcon;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.persistence.NotebookDraft;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.support.editor.Edt;
import org.dustyroom.notes.support.notebook.RasterChecks;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
final class WindowSteps {
    private final FileSession editor;

    void saveAndCheckSnapshotRelease() throws Exception {
        AtomicBoolean released = new AtomicBoolean();
        // The editor receives this notification before the queue schedules file cleanup.
        PropertyChangeListener listener = event -> {
            Notebook live = editor.page.getNotebook();
            Notebook snapshot = editor.files.saves.latest(live).snapshot;
            released.set(snapshot.getPage() == null && snapshot.cachedPage(snapshot.currentIndex()) == null);
        };
        Edt.run(() -> editor.files.addPropertyChangeListener("documentOpened", listener));
        try {
            editor.save();
            assertTrue(released.get(), "Published ink still retained before cleanup");
            editor.assertInk(Color.BLACK.getRGB(), false);
        } finally {
            Edt.run(() -> editor.files.removePropertyChangeListener("documentOpened", listener));
        }
    }

    static void assertAbout(String about) throws Exception {
        for (String required : ROOT.jsonList("editor/files/about.json", String.class)) {
            assertTrue(about.contains(required), required);
        }
        assertTrue(about.matches("(?s).*Version [0-9]+\\.[0-9]+\\.[0-9]+.*"), about);
    }

    static void assertIcon(ImageIcon icon, int logical, int retina) {
        assertEquals(logical, icon.getIconWidth());
        assertEquals(logical, icon.getIconHeight());
        MultiResolutionImage image = assertInstanceOf(MultiResolutionImage.class, icon.getImage());
        assertEquals(retina, new ImageIcon(image.getResolutionVariant(retina, retina)).getIconWidth());
    }

    void assertMenus() throws Exception {
        List<String> expected = ROOT.jsonList("editor/files/menu.json", String.class);
        List<String> actual = Edt.call(() -> IntStream.range(0, editor.root.getJMenuBar().getMenuCount())
                .mapToObj(index -> editor.root.getJMenuBar().getMenu(index).getText())
                .toList());
        assertEquals(expected, actual);
    }

    BufferedImage markFirstPage() throws Exception {
        return Edt.call(() -> {
            BufferedImage first = editor.page.page();
            first.setRGB(0, 0, Color.BLACK.getRGB());
            return first;
        });
    }

    void assertReplaced(BufferedImage previous) throws Exception {
        Edt.run(() -> {
            assertNotSame(previous, editor.page.page());
            assertEquals(0, editor.page.page().getRGB(0, 0));
            assertEquals(Color.BLACK.getRGB(), previous.getRGB(0, 0));
        });
    }

    void assertPage(String raster) throws Exception {
        BufferedImage expected = ROOT.image(raster);
        Edt.run(() -> RasterChecks.assertPixels(expected, editor.page.page(), raster));
    }

    void prepareImportedPage() throws Exception {
        editor.chooseSource("selected.TIF");
        editor.base.installLegacyNotebook(editor.source, Paper.RULED);
        editor.launch();
    }

    void assertImportedPage() throws Exception {
        assertEquals(Paper.RULED, Edt.call(() -> editor.page.getNotebook().getDefaultPaper()));
        assertPage("persistence/user/page.tif");
        assertNull(editor.error);
    }

    void failSaveOnQuit() throws Exception {
        editor.chooseDestination("missing/failed.tif");
        Edt.run(editor.files::requestQuit);
        FileSession.until("Failed write restored the editor", () -> editor.files.isEnabled() && editor.error != null);
        assertEquals(1L, editor.quit.getCount());
        editor.assertInk(Color.BLACK.getRGB(), true);
    }

    void retrySaveOnQuit() throws Exception {
        Files.createDirectory(editor.destination.getParent());
        Edt.run(() -> editor.files.retrySave(editor.destination));
        editor.awaitQuit();
    }

    void cancelOpen() throws Exception {
        editor.error = null;
        editor.chooseSource(null);
        Edt.run(() -> editor.clickFile(1, "Open…"));
    }

    void openAtStartup() throws Exception {
        Path path = ROOT.copy("persistence/user/page.tif", editor.path("夜 notes.TIFF"));
        editor.launch();
        CountDownLatch opened = new CountDownLatch(1);
        try (NotebookDraft draft = new NotebookDraft(editor.directory)) {
            Edt.run(() -> {
                editor.files.addPropertyChangeListener("documentOpened", event -> {
                    assertEquals(path, ((NotebookDocument) event.getNewValue()).getPath());
                    opened.countDown();
                });
                editor.startDraft(draft);
                assertFalse(editor.files.isEnabled());
                editor.files.requestOpen(path);
            });
            assertTrue(opened.await(10, TimeUnit.SECONDS));
            assertEquals(0, editor.openDialogs);
            assertNull(editor.error);
        }
    }

    void stampFirstVersion() throws Exception {
        Edt.run(() -> editor.page.page().setRGB(5, 7, Color.BLACK.getRGB()));
    }

    void stampSecondVersion() throws Exception {
        Edt.run(() -> editor.page.page().setRGB(6, 7, Color.BLUE.getRGB()));
    }

    void assertSecondStampUnsaved() throws Exception {
        try (Notebook second = TiffReader.open(editor.path("second.tiff"))) {
            assertEquals(0, second.getPage().getRGB(6, 7));
        }
    }

    void useUnavailablePositionStore() throws Exception {
        editor.chooseSource("saved.tif");
        editor.chooseDestination("saved.tif");
        Edt.run(() -> editor.install(new RecentNotebooks(editor.directory)));
    }
}
