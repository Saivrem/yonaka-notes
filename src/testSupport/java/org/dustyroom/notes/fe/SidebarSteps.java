package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.PrintResolution;
import org.dustyroom.notes.be.models.SheetSize;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.editor.Edt;

import org.dustyroom.notes.support.editor.sidebar.SidebarView;

import static org.dustyroom.notes.support.editor.sidebar.ThumbnailChecks.*;
import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.dustyroom.notes.support.editor.EditorComponents.layout;
import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
final class SidebarSteps {
    private final FileSession editor;
    private JList<?> list;
    private JButton append;
    private JLabel position;
    private PageCanvas canvas;
    private NotebookFiles files;
    private JRootPane root;

    void launch() throws Exception {
        editor.launch();
        Edt.run(() -> {
            root = editor.root;
            canvas = editor.page;
            files = editor.files;
            PageSidebar sidebar = EditorComponents.find(root, PageSidebar.class);
            list = EditorComponents.find(sidebar, JList.class);
            JPanel actions = (JPanel) EditorComponents.find(sidebar, JScrollPane.class).getViewport().getView();
            append = EditorComponents.find(actions, JButton.class);
            assertEquals("+", append.getText());
            BorderLayout layout = (BorderLayout) root.getContentPane().getLayout();
            JPanel editor = (JPanel) layout.getLayoutComponent(BorderLayout.CENTER);
            JPanel status = (JPanel) ((BorderLayout) editor.getLayout()).getLayoutComponent(BorderLayout.SOUTH);
            position = (JLabel) ((BorderLayout) status.getLayout()).getLayoutComponent(BorderLayout.EAST);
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

    void mark(int x) throws Exception {
        Edt.run(() -> drawDot(x));
    }

    void assertView(String name) throws Exception {
        SidebarView expected = ROOT.jsonMap("editor/sidebar/views.json", SidebarView.class).get(name);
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

    void assertMarkedPreview() throws Exception {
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
            Edt.run(() -> {
                canvas.showNotebook(book);
                checkThinLine(previewIcon(list, 2));
            });
            NotebookDocuments.save(book, editor.path("thin-lines.tif"), true);
        }
    }

    void assertUncachedThinLine() throws Exception {
        try (Notebook reopened = TiffReader.open(editor.path("thin-lines.tif"))) {
            assertNull(reopened.cachedPage(2));
            Edt.run(() -> {
                canvas.showNotebook(reopened);
                root.setSize(960, 720);
                layout(root);
                assertTrue(list.getLastVisibleIndex() >= 2);
            });
            FileSession.until("Off-screen thumbnail", () -> previewIcon(list, 2) != null);
            Edt.run(() -> checkThinLine(previewIcon(list, 2)));
            assertNull(reopened.cachedPage(2));
        }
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
            assertEquals(Color.BLUE.getRGB(), reopened.cachedBackground(1).getRGB(6, 2));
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
