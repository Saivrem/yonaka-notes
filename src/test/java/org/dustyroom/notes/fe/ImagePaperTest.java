package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import java.awt.BorderLayout;
import javax.swing.JPanel;
import javax.swing.JButton;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.JComboBox;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.be.utils.RasterImages;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class ImagePaperTest {
    @Test
    void importedGuideSurvivesResizeEvictionAndReopening(@TempDir Path directory) throws Exception {
        Path source = directory.resolve("guide.png");
        Path target = directory.resolve("notebook.tif");
        ImageIO.write(RasterImages.filled(10, 5, Color.BLUE), "PNG", source.toFile());
        CountDownLatch imported = new CountDownLatch(1);
        try (Notebook notebook = new Notebook(RasterImages.blank(120, 160))) {
            PageCanvas canvas = new PageCanvas(notebook);
            SwingUtilities.invokeAndWait(() -> {
                NotebookFiles files = new NotebookFiles(canvas, () -> null, () -> target, message -> fail(message),
                        () -> NotebookFiles.Decision.CANCEL, () -> {});
                PenToolbar toolbar = new PenToolbar(canvas, files, () -> source);
                canvas.addPropertyChangeListener("page", event -> imported.countDown());
                paperSelector(toolbar).setSelectedItem(Paper.IMAGE);
            });
            assertTrue(imported.await(5, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> {
                assertEquals(Paper.IMAGE, notebook.paper(0));
                assertTrue(notebook.isModified());
                BufferedImage guide = notebook.cachedBackground(0);
                assertEquals(Color.WHITE.getRGB(), guide.getRGB(0, 49));
                assertEquals(Color.BLUE.getRGB(), guide.getRGB(0, 50));
                assertEquals(Color.BLUE.getRGB(), guide.getRGB(119, 109));
                assertEquals(Color.WHITE.getRGB(), guide.getRGB(119, 110));

                canvas.setPenWidth(5);
                PageWorkspace workspace = new PageWorkspace(canvas);
                JScrollPane scroll = new JScrollPane(workspace);
                for (int width : new int[]{300, 100}) {
                    scroll.setSize(width, 90);
                    scroll.doLayout();
                    scroll.getViewport().doLayout();
                    workspace.doLayout();
                    assertEquals(scroll.getViewport().getWidth(), canvas.getWidth() + 2 * canvas.getX());
                    assertEquals(Math.round(canvas.getWidth() * 160.0 / 120), canvas.getHeight());
                    assertTrue(scroll.getVerticalScrollBar().isVisible());
                    assertFalse(scroll.getHorizontalScrollBar().isVisible());
                    scroll.getViewport().setViewPosition(new Point(0, 20));
                    Point mark = SwingUtilities.convertPoint(scroll.getViewport(), canvas.getX() + canvas.getWidth() / 2,
                            canvas.getY() + (int) Math.ceil(80 * canvas.scale()) - 20, canvas);
                    canvas.beginStroke(mark, 1);
                    canvas.endStroke(mark);
                }
                assertEquals(Color.BLACK.getRGB(), notebook.page().getRGB(60, 80));
            });
            notebook.append();
            notebook.append();
            assertNull(notebook.cachedBackground(0));
            Files.delete(source);
            NotebookDocuments.save(notebook, target, false);
        }
        BufferedImage composite = ImageIO.read(target.toFile());
        assertEquals(Color.BLACK.getRGB(), composite.getRGB(60, 80));
        assertEquals(Color.BLUE.getRGB(), composite.getRGB(10, 80));
        try (Notebook reopened = TiffReader.open(target)) {
            assertEquals(Paper.IMAGE, reopened.paper(0));
            assertEquals(Paper.PLAIN, reopened.paper(1));
            Point mark = new Point(60, 80);
            reopened.erase(mark, mark, 9);
            NotebookDocuments.save(reopened, target, false);
        }
        assertEquals(Color.BLUE.getRGB(), ImageIO.read(target.toFile()).getRGB(60, 80));
    }

    @Test
    void cancelAndUnreadableImageKeepExistingGuide(@TempDir Path directory) throws Exception {
        Path corrupt = Files.writeString(directory.resolve("broken.png"), "invalid image");
        AtomicReference<Path> selected = new AtomicReference<>();
        AtomicReference<Runnable> verify = new AtomicReference<>();
        CountDownLatch failed = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            Notebook notebook = new Notebook(RasterImages.blank(20, 20));
            PageCanvas canvas = new PageCanvas(notebook);
            NotebookFiles files = new NotebookFiles(canvas, () -> null, () -> null, message -> failed.countDown(),
                    () -> NotebookFiles.Decision.CANCEL, () -> {});
            PenToolbar toolbar = new PenToolbar(canvas, files, selected::get);
            JComboBox<?> selector = paperSelector(toolbar);
            JButton apply = java.util.Arrays.stream(selector.getParent().getComponents())
                    .filter(JButton.class::isInstance)
                    .map(JButton.class::cast)
                    .filter(button -> "Apply to notebook".equals(button.getText()))
                    .findFirst()
                    .orElseThrow();
            selector.setSelectedItem(Paper.IMAGE);
            assertEquals(Paper.PLAIN, selector.getSelectedItem());
            assertFalse(notebook.isModified());

            BufferedImage guide = RasterImages.filled(20, 20, Color.RED);
            notebook.setImagePaper(guide);
            canvas.showNotebook(notebook);
            assertFalse(apply.isEnabled());
            selected.set(corrupt);
            verify.set(() -> {
                assertTrue(files.isEnabled());
                assertSame(guide, notebook.cachedBackground(0));
                assertEquals(Paper.IMAGE, selector.getSelectedItem());
                assertFalse(apply.isEnabled());
            });
            selector.setSelectedItem(Paper.IMAGE);
        });
        assertTrue(failed.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(verify.get());
    }

    private static JComboBox<?> paperSelector(PenToolbar toolbar) {
        BorderLayout layout = (BorderLayout) toolbar.getLayout();
        JPanel paperTools = (JPanel) layout.getLayoutComponent(BorderLayout.SOUTH);
        return EditorComponents.find(paperTools, JComboBox.class);
    }
}
