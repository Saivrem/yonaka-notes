package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.be.utils.RasterImages;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.editor.Edt;

import static org.junit.jupiter.api.Assertions.*;

final class ImagePaperFixture {
    private final CanvasFixture canvas;
    private final Path target;
    private final CountDownLatch failed = new CountDownLatch(1);
    private final CountDownLatch imported = new CountDownLatch(1);
    private final NotebookFiles files;
    private final AbstractButton selector;
    private final PageMenu menu;
    private Path selected;
    private String error;

    ImagePaperFixture(CanvasFixture canvas, NotebookProfile profile, Path target) {
        this.canvas = canvas;
        this.target = target;
        canvas.open();
        PageCanvas page = canvas.getPage();
        NotebookLibrary library = new NotebookLibrary(profile.recent(), profile.getPreferences());
        files = new NotebookFiles(page, profile, library, () -> null, () -> target, message -> {
            error = message;
            failed.countDown();
        }, () -> SaveDecision.CANCEL, () -> {});
        menu = new PageMenu(page, files, () -> selected);
        selector = EditorComponents.button(menu, Paper.IMAGE.toString());
        page.addPropertyChangeListener("page", event -> imported.countDown());
    }

    void choose(Path file) throws Exception {
        Edt.run(() -> {
            selected = file;
            selector.doClick();
        });
    }

    void awaitGuide() throws Exception {
        assertTrue(imported.await(5, TimeUnit.SECONDS), "Image imported");
        Edt.run(() -> {
            Notebook book = canvas.getPage().getNotebook();
            assertEquals(Paper.IMAGE, book.paper(0));
            assertTrue(book.isModified());
            canvas.assertPixels("guide", book.cachedBackground(0));
        });
    }

    void drawAfterResizing(int... widths) throws Exception {
        Edt.run(() -> {
            PageCanvas page = canvas.getPage();
            page.setPenWidth(5);
            ViewportFixture viewport = new ViewportFixture(page);
            for (int width : widths) {
                viewport.markCenterAfterResize(width, 90);
            }
            canvas.assertInk("marked");
        });
    }

    void evictGuideAndSave(Path source) throws Exception {
        Notebook book = canvas.getPage().getNotebook();
        book.append();
        book.append();
        assertNull(book.cachedBackground(0));
        Files.delete(source);
        NotebookDocuments.save(book, target, false);
    }

    void assertComposite(String state) throws Exception {
        canvas.assertJpegPixels(state, ImageIO.read(target.toFile()), 4);
    }

    void eraseInReopenedNotebook() throws Exception {
        try (Notebook reopened = TiffReader.open(target)) {
            assertEquals(Paper.IMAGE, reopened.paper(0));
            assertEquals(Paper.PLAIN, reopened.paper(1));
            canvas.assertPixels("marked", reopened.getPage());
            Point mark = new Point(60, 80);
            reopened.erase(mark, mark, 9);
            NotebookDocuments.save(reopened, target, false);
        }
    }

    void assertCancelled() throws Exception {
        Edt.run(() -> {
            assertTrue(EditorComponents.button(menu, Paper.PLAIN.toString()).isSelected());
            assertFalse(canvas.getPage().getNotebook().isModified());
        });
    }

    BufferedImage installExistingGuide() throws Exception {
        return Edt.call(() -> {
            BufferedImage guide = RasterImages.filled(20, 20, Color.RED);
            Notebook book = canvas.getPage().getNotebook();
            book.setImagePaper(guide);
            canvas.getPage().showNotebook(book);
            assertFalse(EditorComponents.button(menu, "Apply to notebook").isEnabled());
            return guide;
        });
    }

    void assertImportFailed(BufferedImage expectedGuide) throws Exception {
        assertTrue(failed.await(5, TimeUnit.SECONDS), "Image error received");
        Edt.run(() -> {
            assertNotNull(error);
            assertTrue(files.isEnabled());
            assertSame(expectedGuide, canvas.getPage().getNotebook().cachedBackground(0));
            assertTrue(selector.isSelected());
            assertFalse(EditorComponents.button(menu, "Apply to notebook").isEnabled());
        });
    }
}
