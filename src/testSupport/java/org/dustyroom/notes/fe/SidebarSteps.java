package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.UIManager;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.PrintResolution;
import org.dustyroom.notes.be.models.SheetSize;
import org.dustyroom.notes.be.models.StoredPage;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.be.services.NotebookFactory;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.editor.Edt;

import org.dustyroom.notes.support.editor.sidebar.SidebarView;

import static org.dustyroom.notes.support.editor.sidebar.ThumbnailChecks.*;
import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
final class SidebarSteps {
    private final FileSession editor;
    private JList<?> list;
    private JButton append;
    private JLabel position;
    private PageCanvas canvas;
    private NotebookFiles files;
    private PageSidebar sidebar;
    private JRootPane root;
    private SidebarPreviews previews;

    void launch() throws Exception {
        editor.launch();
        Edt.run(() -> {
            root = editor.root;
            previews = new SidebarPreviews(root);
            canvas = editor.page;
            files = editor.files;
            sidebar = EditorComponents.find(root, PageSidebar.class);
            list = EditorComponents.find(sidebar, JList.class);
            JPanel actions = (JPanel) EditorComponents.find(sidebar, JScrollPane.class).getViewport().getView();
            append = EditorComponents.find(actions, JButton.class);
            assertEquals("+", append.getText());
            BorderLayout layout = (BorderLayout) sidebar.getParent().getLayout();
            JPanel status = (JPanel) layout.getLayoutComponent(BorderLayout.SOUTH);
            position = EditorComponents.find(status, JLabel.class);
        });
    }

    void openBlankNotebook() throws Exception {
        editor.chooseSource("two-sheets.tif");
        try (Notebook existing = Notebook.blank(84, 84)) {
            NotebookDocuments.save(existing, editor.source, true);
        }
        launch();
        editor.open();
    }

    void openSavedPair() throws Exception {
        openBlankNotebook();
        mark(21);
        append();
        mark(63);
        editor.save();
    }

    void openSavedTrio() throws Exception {
        openSavedPair();
        append();
        select(1);
        saveAndReopen();
    }

    void saveAndReopen() throws Exception {
        editor.save();
        editor.open();
    }

    void renameAndOpen(String oldName, String newName) throws Exception {
        Files.move(editor.path(oldName), editor.path(newName));
        open(newName);
    }

    void open(String file) throws Exception {
        editor.chooseSource(file);
        editor.open();
    }

    void append() throws Exception {
        editor.busy(append::doClick);
    }

    void select(int index) throws Exception {
        editor.busy(() -> list.setSelectedIndex(index));
    }

    void clickThumbnail(int row) throws Exception {
        editor.busy(() -> {
            Point center = center(row);
            mouse(MouseEvent.MOUSE_PRESSED, center);
            mouse(MouseEvent.MOUSE_RELEASED, center);
        });
    }

    void moveLastToFront() throws Exception {
        Edt.run(() -> {
            Icon first = previews.icon(0);
            Icon second = previews.icon(1);
            Icon last = previews.icon(2);
            int x = center(0).x;
            int y = list.getCellBounds(0, 0).y;
            int before = CanvasFixture.painted(list).getRGB(x, y);
            Point target = drag(2, 0, false);
            try {
                assertPage(2, 3);
                assertFalse(canvas.getNotebook().isModified());
                int marker = CanvasFixture.painted(list).getRGB(x, y);
                assertNotEquals(before, marker, "Insertion line above the first thumbnail");
                assertEquals(UIManager.getColor("List.selectionBackground").getRGB(), marker);
            } finally {
                mouse(MouseEvent.MOUSE_RELEASED, target);
            }
            assertEquals(before, CanvasFixture.painted(list).getRGB(x, y), "Insertion line removed");
            assertSame(last, previews.icon(0));
            assertSame(first, previews.icon(1));
            assertSame(second, previews.icon(2));
        });
    }

    void scrollToTopDuringDrag() throws Exception {
        previews.paintThenAwait(3);
        Edt.run(() -> {
            JViewport viewport = EditorComponents.find(sidebar, JScrollPane.class).getViewport();
            int height = list.getFixedCellHeight();
            viewport.setExtentSize(new Dimension(viewport.getWidth(), 2 * height));
            viewport.setViewPosition(new Point(0, height));
            // The list can still use its inactive selection color while the pointer is already dragging.
            list.setSelectionBackground(list.getBackground());
            Point target = drag(2, 1, false);
            try {
                viewport.setViewPosition(new Point());
                target.translate(0, -height);
                int marker = CanvasFixture.painted(list).getRGB(target.x, 0);
                assertEquals(UIManager.getColor("List.selectionBackground").getRGB(), marker, "Insertion line after scrolling");
            } finally {
                mouse(MouseEvent.MOUSE_RELEASED, target);
            }
        });
    }

    void moveFirstToEndWhileLoading() throws Exception {
        previews.changeAfterPaint(() -> {
            Point target = drag(0, 2, true);
            mouse(MouseEvent.MOUSE_RELEASED, target);
        });
    }

    void dragLastOver(int row, boolean below, String release) throws Exception {
        Edt.run(() -> {
            previews.paint();
            Point target = drag(2, row, below);
            try {
                switch (release) {
                    case "escape" -> {
                        Object key = list.getInputMap().get(KeyStroke.getKeyStroke("ESCAPE"));
                        assertNotNull(key, "Escape is bound during the drag");
                        list.getActionMap().get(key).actionPerformed(null);
                    }
                    case "outside" -> target.x = -1;
                    case "drop" -> { }
                    default -> throw new IllegalArgumentException(release);
                }
            } finally {
                mouse(MouseEvent.MOUSE_RELEASED, target);
            }
        });
    }

    private Point drag(int from, int row, boolean below) {
        Point target = center(row);
        int quarter = list.getFixedCellHeight() / 4;
        target.translate(0, below ? quarter : -quarter);
        mouse(MouseEvent.MOUSE_PRESSED, center(from));
        mouse(MouseEvent.MOUSE_DRAGGED, target);
        return target;
    }

    private Point center(int row) {
        Rectangle cell = list.getCellBounds(row, row);
        return new Point((int) cell.getCenterX(), (int) cell.getCenterY());
    }

    private void mouse(int type, Point point) {
        int button = type == MouseEvent.MOUSE_DRAGGED ? MouseEvent.NOBUTTON : MouseEvent.BUTTON1;
        int modifiers = type == MouseEvent.MOUSE_RELEASED ? 0 : MouseEvent.BUTTON1_DOWN_MASK;
        list.dispatchEvent(new MouseEvent(list, type, 0, modifiers, point.x, point.y, 1, false, button));
    }

    void assertUnchangedTrio() throws Exception {
        assertView("middleOfThree");
        Edt.run(() -> {
            assertFalse(canvas.undo.isEnabled());
            assertFalse(canvas.redo.isEnabled());
        });
    }

    void mark(int x) throws Exception {
        Edt.run(() -> drawDot(x));
    }

    void assertView(String name) throws Exception {
        SidebarView expected = ROOT.jsonMap("editor/sidebar/views.json", SidebarView.class).get(name);
        if (expected.getPreviews() != null) {
            previews.paintThenAwait(expected.getPreviews().size());
        }
        Edt.run(() -> {
            assertPage(expected.getPage(), expected.getCount());
            if (expected.getModified() != null) {
                assertEquals(expected.getModified(), canvas.getNotebook().isModified(), name);
            }
            if (expected.getCanvas() != null) {
                assertCanvas(expected.getCanvas().getFirst(), expected.getCanvas().getLast());
            }
            if (expected.getPreviews() != null) {
                for (int i = 0; i < expected.getPreviews().size(); i++) {
                    List<Boolean> dots = expected.getPreviews().get(i);
                    assertPreview(list, i, dots.getFirst(), dots.getLast());
                }
            }
        });
    }

    Icon readyFirstThumbnail() throws Exception {
        previews.paintThenAwait(2);
        return Edt.call(() -> {
            assertPage(2, 2);
            assertPreview(list, 0, true, false);
            assertPreview(list, 1, false, true);
            return previews.icon(0);
        });
    }

    private ThumbnailLoader queuedFirstPreview() throws Exception {
        return Edt.call(() -> {
            assertPage(2, 2);
            assertNull(canvas.getNotebook().cachedPage(0));
            return sidebar.preparePreview(0);
        });
    }

    void quitBeforeThumbnailStarts() throws Exception {
        StoredPage first = Edt.call(() -> canvas.getNotebook().storedPage(0));
        try (ThumbnailLoader queued = queuedFirstPreview()) {
            Edt.run(files::requestQuit);
            editor.awaitQuit();
            assertThrows(IOException.class, () -> first.read(0), "Quit must release the pinned TIFF");

            queued.execute();
            assertNull(queued.get(10, TimeUnit.SECONDS), "A retired preview must skip decoding");
        }
    }

    void resumePreviewsAfterFailedQuit() throws Exception {
        editor.chooseDestination("missing/failed.tif");
        editor.saveAs();
        editor.assertErrorContains("failed.tif");
        try (ThumbnailLoader queued = queuedFirstPreview()) {
            Edt.run(files::requestQuit);
            assertEquals(1L, editor.quit.getCount());
            assertTrue(Edt.call(files::isEnabled));
            readyFirstThumbnail();
            queued.execute();
            queued.get(10, TimeUnit.SECONDS);
        }
    }

    void assertFirstThumbnailReused(Icon expected) throws Exception {
        Edt.run(() -> {
            assertPage(1, 2);
            assertSame(expected, previews.icon(0), "First sheet before repaint");
            assertPreview(list, 0, true, false);
        });
        previews.paintThenAwait(2);
        Edt.run(() -> {
            assertSame(expected, previews.icon(0), "First sheet after repaint");
            assertPreview(list, 0, true, false);
        });
    }

    void assertFirstPaintStartsThumbnailLoading() throws Exception {
        Edt.run(() -> {
            previews.assertWaitingForPaint();
            previews.paint();
            previews.assertWaitingForPaint();
        });
        previews.await(Edt.call(() -> canvas.getNotebook().currentIndex()));
    }

    void drawWhileLoading() throws Exception {
        previews.changeAfterPaint(() -> drawDot(21));
    }

    void undoWhileLoading() throws Exception {
        previews.changeAfterPaint(() -> canvas.undo.actionPerformed(null));
    }

    void selectFirstSheetWhileLoading() throws Exception {
        previews.changeAfterPaint(() -> {
            Notebook notebook = canvas.getNotebook();
            notebook.select(0);
            canvas.showNotebook(notebook, false);
        });
    }

    void createNotebookWhileLoading() throws Exception {
        previews.changeAfterPaint(() -> {
            editor.decision = SaveDecision.DISCARD;
            editor.clickFile(0, "New Notebook");
        });
    }

    void changePaperWhileLoading() throws Exception {
        previews.changeAfterPaint(() -> {
            Notebook notebook = canvas.getNotebook();
            notebook.setPaper(notebook.currentIndex(), Paper.GRID);
            canvas.showNotebook(notebook);
        });
    }

    void assertLeftMarkOnly() throws Exception {
        previews.paintThenAwait(1);
        Edt.run(() -> assertPreview(list, 0, true, false));
    }

    void assertNewNotebookThumbnail() throws Exception {
        try (Notebook expected = NotebookFactory.createBlank()) {
            assertBlankThumbnail(expected, Paper.PLAIN);
        }
    }

    void assertChangedPaperThumbnail() throws Exception {
        try (Notebook expected = Notebook.blank(84, 84)) {
            assertBlankThumbnail(expected, Paper.GRID);
        }
    }

    private void assertBlankThumbnail(Notebook expected, Paper paper) throws Exception {
        previews.paintThenAwait(1);
        Edt.run(() -> {
            assertEquals(paper, canvas.getNotebook().paper(0));
            PageThumbnail blank = new PageThumbnail(expected.getPage(), null, paper, expected.density(0));
            assertMatches(blank, previews.icon(0));
        });
    }

    void assertMarkedPreview() throws Exception {
        previews.paintThenAwait(2);
        Edt.run(() -> assertPreview(list, 1, false, true));
    }

    UUID assertCopyIdentity(String original, String copy) throws Exception {
        UUID originalId = TiffReader.details(editor.path(original)).getInfo().getId();
        assertNotEquals(originalId, TiffReader.details(editor.path(copy)).getInfo().getId());
        return originalId;
    }

    void shorten(String name, UUID id) throws Exception {
        try (Notebook shortened = Notebook.blank(84, 84)) {
            shortened.setId(id);
            NotebookDocuments.save(shortened, editor.path(name), false);
        }
    }

    void drawThinLineAndSave() throws Exception {
        try (Notebook book = Notebook.blank(420, 420)) {
            book.append();
            book.append();
            BufferedImage source = ROOT.image("editor/sidebar/thin-line.png");
            book.getPage().setData(source.getRaster());
            NotebookDocuments.save(book, editor.path("thin-lines.tif"), true);
        }
        open("thin-lines.tif");
        select(2);
        previews.paintThenAwait(3);
        Edt.run(() -> checkThinLine(previewIcon(list, 2)));
    }

    void assertUncachedThinLine() throws Exception {
        open("thin-lines.tif");
        Edt.run(() -> {
            assertNull(canvas.getNotebook().cachedPage(2));
            previews.paint();
            assertTrue(list.getLastVisibleIndex() >= 2);
        });
        previews.await(2);
        Edt.run(() -> {
            checkThinLine(previewIcon(list, 2));
            assertNull(canvas.getNotebook().cachedPage(2));
        });
    }

    void paper(Paper preset) throws Exception {
        editor.busy(() -> files.changePaper(preset));
    }

    void appendInherited() throws Exception {
        editor.busy(() -> files.appendPage(true));
    }

    void applyNotebookPaper() throws Exception {
        Edt.run(() -> EditorComponents.button(root, "Apply to notebook").doClick());
    }

    void assertPapers(String name) throws Exception {
        List<Paper> expected = ROOT.jsonListMap("editor/sidebar/paper.json", Paper.class).get(name);
        Edt.run(() -> {
            Notebook book = canvas.getNotebook();
            assertEquals(expected.size(), list.getModel().getSize(), name);
            List<Paper> actual = IntStream.range(0, book.pageCount())
                                          .mapToObj(book::paper)
                                          .toList();
            assertEquals(expected, actual, name);
        });
    }

    void deleteThumbnail(int index) throws Exception {
        editor.busy(() -> clickTrash(index));
    }

    void deleteActive() throws Exception {
        editor.busy(() -> deleteItem(root).doClick());
    }

    void attemptLastDeletion() throws Exception {
        Edt.run(() -> clickTrash(0));
    }

    void undo() throws Exception {
        editor.busy(() -> root.getJMenuBar().getMenu(1).getItem(0).doClick());
    }

    void undoMove() throws Exception {
        Edt.run(() -> root.getJMenuBar().getMenu(1).getItem(0).doClick(0));
    }

    void redoMove() throws Exception {
        Edt.run(() -> root.getJMenuBar().getMenu(1).getItem(1).doClick(0));
    }

    void assertDeleteEnabled(boolean enabled) throws Exception {
        assertEquals(enabled, Edt.call(() -> deleteItem(root).isEnabled()));
    }

    void assertSelected(int index) throws Exception {
        assertEquals(index, Edt.call(list::getSelectedIndex));
        assertEquals(index, Edt.call(() -> canvas.getNotebook().currentIndex()));
    }

    void cancelImage() throws Exception {
        Edt.run(() -> files.appendImage(null));
        assertFalse(Edt.call(() -> canvas.getNotebook().isModified()));
    }

    void rejectDamagedImage() throws Exception {
        Path damaged = ROOT.copy("home/damaged.tif", editor.path("damaged.png"));
        editor.busy(() -> files.appendImage(damaged));
        assertEquals(1, editor.errors);
        assertEquals(1, Edt.call(() -> canvas.getNotebook().pageCount()));
        assertFalse(Edt.call(() -> canvas.getNotebook().isModified()));
    }

    void appendStamp() throws Exception {
        Path source = ROOT.copy("editor/sidebar/stamp.png", editor.path("stamp.png"));
        editor.busy(() -> files.appendImage(source));
    }

    void assertHalfUnitPage() throws Exception {
        Edt.run(() -> {
            Notebook notebook = canvas.getNotebook();
            assertEquals(1, notebook.currentIndex());
            assertEquals(2, notebook.pageCount());
            assertEquals(Paper.IMAGE, notebook.paper(1));
            assertEquals(Paper.PLAIN, notebook.getDefaultPaper());
            assertEquals(0, canvas.page().getRGB(6, 2));
            assertEquals(Color.BLUE.getRGB(), notebook.cachedBackground(1).getRGB(6, 2));
            assertEquals(Color.WHITE.getRGB(), notebook.cachedBackground(1).getRGB(0, 0));
            PageWorkspace workspace = EditorComponents.find(root, PageWorkspace.class);
            workspace.setZoom(ZoomMode.MANUAL, 200);
            workspace.setSize(100, 100);
            workspace.doLayout();
            assertEquals(7, canvas.getWidth());
            assertEquals(3, canvas.getHeight());
        });
    }

    void saveWithoutSource() throws Exception {
        Files.delete(editor.path("stamp.png"));
        NotebookDocuments.save(canvas.getNotebook(), editor.path("notebook.tif"), false);
    }

    void assertReopenedStamp() throws Exception {
        try (Notebook reopened = TiffReader.open(editor.path("notebook.tif"))) {
            assertEquals(3, reopened.pageCount());
            reopened.select(1);
            assertEquals(2, reopened.density(1));
            assertEquals(7, reopened.getPage().getWidth());
            assertEquals(3, reopened.getPage().getHeight());
            assertEquals(Color.BLUE.getRGB(), reopened.readOriginal(1).getRGB(6, 2));
            assertEquals(0xff2a2931, reopened.cachedBackground(1).getRGB(6, 2));
            reopened.select(2);
            assertEquals(Paper.PLAIN, reopened.paper(2));
            assertEquals(7, reopened.getPage().getWidth());
            assertEquals(3, reopened.getPage().getHeight());
        }
    }

    void cancelSizedPage() throws Exception {
        Edt.run(() -> {
            files.appendSizedPage(null);
            assertEquals(1, canvas.getNotebook().pageCount());
        });
    }

    void appendSizedPage(double width, double height, int dpi) throws Exception {
        editor.busy(() -> files.appendSizedPage(SheetSize.millimetres(width, height, dpi)));
    }

    void assertInheritedPrintSize(int dpi, int width, int height) throws Exception {
        Edt.run(() -> {
            Notebook notebook = canvas.getNotebook();
            assertEquals(2, notebook.currentIndex());
            assertNull(notebook.resolution(0));
            assertEquals(PrintResolution.dpi(dpi), notebook.resolution(1));
            assertEquals(PrintResolution.dpi(dpi), notebook.resolution(2));
            assertEquals(width, canvas.page().getWidth());
            assertEquals(height, canvas.page().getHeight());
        });
    }

    private JMenuItem deleteItem(JRootPane root) {
        JMenu menu = root.getJMenuBar().getMenu(3);
        JMenuItem item = menu.getItem(menu.getItemCount() - 1);
        assertEquals("Delete Page", item.getText());
        return item;
    }

    private void clickTrash(int index) {
        list.setSize(list.getPreferredSize());
        Rectangle cell = list.getCellBounds(index, index);
        for (int type : new int[]{MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED}) {
            list.dispatchEvent(new MouseEvent(list, type, 0, 0, cell.x + cell.width - 14, cell.y + cell.height - 14,
                    1, false, MouseEvent.BUTTON1));
        }
    }

    private void assertPage(int number, int count) {
        assertEquals(count, list.getModel().getSize());
        assertEquals(count, canvas.getNotebook().pageCount());
        assertEquals(number, list.getSelectedValue());
        assertEquals(number - 1, canvas.getNotebook().currentIndex());
        assertEquals("Page %d / %d".formatted(number, count), position.getText());
    }

    private void drawDot(int x) {
        canvas.setSize(canvas.getPreferredSize());
        canvas.setPenWidth(5);
        for (int type : new int[]{MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED}) {
            canvas.dispatchEvent(new MouseEvent(canvas, type, 0, 0, x, 42, 1, false, MouseEvent.BUTTON1));
        }
    }

    private void assertCanvas(boolean left, boolean right) {
        assertEquals(left ? Color.BLACK.getRGB() : 0, canvas.page().getRGB(42, 84));
        assertEquals(right ? Color.BLACK.getRGB() : 0, canvas.page().getRGB(126, 84));
    }
}
