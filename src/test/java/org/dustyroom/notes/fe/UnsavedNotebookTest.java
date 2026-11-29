package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.*;
import org.dustyroom.notes.be.io.TiffReader;
import org.junit.jupiter.api.Test;
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.models.NotebookCover;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class UnsavedNotebookTest {
    @TempDir Path directory;
    private NotebookFiles files;
    private PageCanvas page;
    private Path openPath;
    private Path savePath;
    private NotebookFiles.Decision decision = NotebookFiles.Decision.CANCEL;
    private int prompts;
    private final CountDownLatch quit = new CountDownLatch(1);
    private boolean repeatQuit;
    private String error;

    private void installAndDraw() {
        JRootPane root = new JRootPane();
        files = NotebookWindow.installEditor(root, new Appearance(),
                () -> new NotebookInfo(null, "", "", NotebookCover.PAGE), () -> openPath, () -> savePath, message -> error = message,
                () -> {
                    prompts++;
                    if (repeatQuit) {
                        repeatQuit = false;
                        files.requestQuit();
                    }
                    return decision;
                }, quit::countDown);
        page = EditorComponents.find(root, PageCanvas.class);
        page.setSize(page.getPreferredSize());
        for (int type : new int[]{MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED}) {
            page.dispatchEvent(new MouseEvent(page, type, 0, 0, 3, 4, 1, false, MouseEvent.BUTTON1));
        }
    }

    @Test
    void cancelledActionsKeepInkAndDiscardCreatesACleanNotebook() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            installAndDraw();
            files.getItem(0).doClick();
            files.requestQuit();
            files.getItem(1).doClick();
            assertEquals(2, prompts);
            openPath = directory.resolve("another.tif");
            files.getItem(1).doClick();
            assertEquals(3, prompts);
            decision = NotebookFiles.Decision.SAVE;
            files.requestQuit(); // Cancel the save picker.
            assertEquals(1L, quit.getCount());
            assertTrue(page.notebook().isModified());
            assertEquals(Color.BLACK.getRGB(), page.page().getRGB(6, 8));

            decision = NotebookFiles.Decision.DISCARD;
            savePath = directory.resolve("new.tiff");
        });
        runAndWait(() -> files.getItem(0).doClick());
        SwingUtilities.invokeAndWait(() -> {
            assertFalse(page.notebook().isModified());
            assertEquals(0, page.page().getRGB(6, 8));
            files.requestQuit();
            assertEquals(5, prompts);
        });
        assertTrue(quit.await(5, TimeUnit.SECONDS));
    }

    @Test
    void quitWaitsForSuccessfulSaveAndCanRetryAfterFailure() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            installAndDraw();
            decision = NotebookFiles.Decision.SAVE;
            savePath = directory.resolve("missing/failed.tif");
        });
        runAndWait(() -> files.requestQuit());
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(1L, quit.getCount());
            assertTrue(page.notebook().isModified());
            assertNotNull(error);
            savePath = directory.resolve("retry.tif");
        });
        runAndWait(() -> files.requestQuit());
        assertTrue(quit.await(5, TimeUnit.SECONDS));
        assertEquals(Color.BLACK.getRGB(), TiffReader.open(savePath).page().getRGB(6, 8));
    }

    @Test
    void repeatedQuitDuringConfirmationAndCleanupIsIgnored() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            installAndDraw();
            repeatQuit = true;
            files.requestQuit();
            assertEquals(1, prompts);
            assertTrue(files.isEnabled());
            assertTrue(page.notebook().isModified());

            decision = NotebookFiles.Decision.DISCARD;
            files.requestQuit();
            files.requestQuit();
            assertEquals(2, prompts);
            assertFalse(files.isEnabled());
        });
        assertTrue(quit.await(5, TimeUnit.SECONDS));
    }

    @Test
    void failedOpenAfterDiscardKeepsNotebookModified() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            installAndDraw();
            decision = NotebookFiles.Decision.DISCARD;
            openPath = directory.resolve("missing.tif");
        });
        runAndWait(() -> files.getItem(1).doClick());
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(page.notebook().isModified());
            assertEquals(Color.BLACK.getRGB(), page.page().getRGB(6, 8));
            assertNotNull(error);
        });
    }

    private void runAndWait(Runnable action) throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            files.addPropertyChangeListener("enabled", event -> {
                if (files.isEnabled()) {
                    done.countDown();
                }
            });
            action.run();
            assertFalse(files.isEnabled());
            files.requestQuit();
            assertEquals(1L, quit.getCount());
        });
        assertTrue(done.await(5, TimeUnit.SECONDS));
    }
}
