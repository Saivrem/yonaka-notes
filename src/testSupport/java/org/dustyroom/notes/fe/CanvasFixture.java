package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.JPopupMenu;
import javax.swing.MenuElement;
import javax.swing.MenuSelectionManager;
import javax.swing.JRootPane;
import javax.swing.JSlider;
import javax.swing.KeyStroke;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.PaperRenderer;
import org.dustyroom.notes.be.utils.RasterImages;
import org.dustyroom.notes.support.editor.CanvasCase;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.editor.PointerSample;
import org.dustyroom.notes.support.notebook.RasterChecks;

import static java.awt.event.MouseEvent.*;
import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
final class CanvasFixture {
    private final Function<JRootPane, NotebookFiles> installer;
    private final Consumer<Notebook> owner;
    private final CanvasCase data;
    @Getter private JRootPane root;
    @Getter private PageCanvas page;
    @Getter private NotebookFiles files;

    void open() {
        if ("editor".equals(data.getSurface())) {
            root = new JRootPane();
            files = installer.apply(root);
            page = EditorComponents.find(root, PageCanvas.class);
            owner.accept(page.getNotebook());
        } else {
            Notebook book = switch (data.getSurface()) {
                case "blank" -> Notebook.blank(data.getWidth(), data.getHeight());
                case "transparent" -> new Notebook(RasterImages.blank(data.getWidth(), data.getHeight()));
                case "white" -> new Notebook(RasterImages.filled(data.getWidth(), data.getHeight(), Color.WHITE));
                case "black" -> new Notebook(RasterImages.filled(data.getWidth(), data.getHeight(), Color.BLACK));
                default -> throw new IllegalArgumentException(data.getSurface());
            };
            owner.accept(book);
            page = new PageCanvas(book);
        }
        if (data.getViewWidth() == 0) {
            page.setSize(page.getPreferredSize());
        } else {
            page.setSize(data.getViewWidth(), data.getViewHeight());
        }
    }

    void attachCanvasToRoot() {
        root = new JRootPane();
        root.setContentPane(page);
        root.setSize(page.getSize());
        root.doLayout();
    }

    void usePresetMenu(boolean submenu) {
        MenuSelectionManager menus = MenuSelectionManager.defaultManager();
        MenuElement[] previous = menus.getSelectedPath();
        JPopupMenu presets = new JPopupMenu();
        JMenu backgrounds = new JMenu();
        presets.add(backgrounds);
        MenuElement[] path = submenu
                ? new MenuElement[]{presets, backgrounds, backgrounds.getPopupMenu()}
                : new MenuElement[]{presets};
        try {
            menus.setSelectedPath(path);
            gesture("nativeHover");
            assertPreview("hidden");
            gesture("presetClick");
            assertInk("unmarked");
            assertFalse(page.getNotebook().isModified());
        } finally {
            menus.setSelectedPath(previous);
        }
    }

    void showFreshSheet() {
        Notebook next = new Notebook(RasterImages.filled(data.getWidth(), data.getHeight(), Color.WHITE));
        owner.accept(next);
        page.showNotebook(next);
    }

    void gesture(String name) {
        assertNotNull(data.getGestures().get(name), name);
        for (PointerSample sample : data.getGestures().get(name)) {
            Point point = sample.point();
            switch (sample.getEvent()) {
                case "nativeHover" -> TabletInput.route(page, point, PenPhase.MOVE, false, sample.getPressure());
                case "nativeDown" -> TabletInput.route(page, point, PenPhase.DOWN, true, sample.getPressure());
                case "nativeUp" -> TabletInput.route(page, point, PenPhase.UP, true, sample.getPressure());
                case "down" -> page.beginStroke(point, sample.getPressure());
                case "stroke" -> page.continueStroke(point, sample.getPressure());
                case "up" -> page.endStroke(point);
                case "press" -> mouse(MOUSE_PRESSED, BUTTON1, point);
                case "secondary" -> mouse(MOUSE_PRESSED, BUTTON3, point);
                case "drag" -> mouse(MOUSE_DRAGGED, NOBUTTON, point);
                case "release" -> mouse(MOUSE_RELEASED, BUTTON1, point);
                case "move" -> mouse(MOUSE_MOVED, NOBUTTON, point);
                default -> throw new IllegalArgumentException("Unknown pointer event " + sample.getEvent());
            }
        }
    }

    private void mouse(int type, int button, Point point) {
        int modifiers = type == MOUSE_DRAGGED ? BUTTON1_DOWN_MASK : 0;
        page.dispatchEvent(new MouseEvent(page, type, 0, modifiers, point.x, point.y, 1, false, button));
    }

    void click(String button) {
        EditorComponents.button(root, button).doClick(0);
    }

    void chooseSelection(String entry) {
        AbstractButton picker = EditorComponents.button(root.getContentPane(), "Drawing tool: Pen");
        AbstractButton selection = EditorComponents.button(root.getContentPane(), "Select and move ink");
        assertNull(EditorComponents.button(picker.getComponentPopupMenu(), "Selection"));
        if ("Edit".equals(entry)) {
            EditorComponents.button(edit(), "Selection").doClick(0);
        } else {
            selection.doClick(0);
        }
        assertSame(ToolIcon.SELECTION, selection.getIcon());
        assertEquals("Select and move ink", selection.getToolTipText());
        assertEquals("Select and move ink", selection.getAccessibleContext().getAccessibleName());
        assertTrue(selection.isSelected());
    }

    void selectEraserAndActivateSelection() {
        click("Eraser");
        click("Select and move ink");
    }

    void assertPointerFocusPolicy(String name) {
        AbstractButton button = EditorComponents.button(root.getContentPane(), name);
        assertFalse(button.isRequestFocusEnabled());
        assertTrue(button.isFocusable());
    }

    void assertSelectionActive() {
        assertTrue(page.isSelecting());
        assertTrue(EditorComponents.button(root.getContentPane(), "Select and move ink").isSelected());
    }

    void resumeWriting() {
        click("Select and move ink");
        assertFalse(page.isSelecting());
        assertTrue(width().isEnabled());
    }

    JSlider width() {
        return EditorComponents.find(root, JSlider.class);
    }

    JMenu edit() {
        return root.getJMenuBar().getMenu(1);
    }

    void undo() {
        page.undo.actionPerformed(null);
    }

    void redo() {
        page.redo.actionPerformed(null);
    }

    void editUndo() {
        edit().getItem(0).doClick(0);
    }

    void editRedo() {
        edit().getItem(1).doClick(0);
    }

    void escape() {
        Object binding = page.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke("ESCAPE"));
        page.getActionMap().get(binding).actionPerformed(null);
    }

    AbstractButton historyButton(int position) {
        PenToolbar toolbar = EditorComponents.find(root, PenToolbar.class);
        return EditorComponents.button(toolbar, position == 0 ? "Undo" : "Redo");
    }

    void assertInk(String state) {
        assertPixels(state, page.page());
    }

    void assertPixels(String state, BufferedImage image) {
        assertNotNull(data.getPixels().get(state), state);
        data.getPixels().get(state).assertMatches(image, state);
    }

    void assertJpegPixels(String state, BufferedImage image, int tolerance) {
        data.getPixels().get(state).assertJpegMatches(image, tolerance);
    }

    void assertPreview(String state) {
        assertPixels(state, painted(page));
    }

    static BufferedImage painted(PageCanvas canvas) {
        BufferedImage image = new BufferedImage(canvas.getWidth(), canvas.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            canvas.paint(graphics);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    void assertRenderedPage() {
        mouse(MOUSE_EXITED, NOBUTTON, new Point(-1, -1));
        Notebook notebook = page.getNotebook();
        int width = page.getWidth();
        int height = page.getHeight();
        BufferedImage expected = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D sheet = expected.createGraphics();
        try {
            sheet.scale((double) width / page.page().getWidth(), (double) height / page.page().getHeight());
            PaperRenderer.paint(sheet, page.page(), notebook.cachedBackground(notebook.currentIndex()),
                    notebook.paper(notebook.currentIndex()), page.page().getWidth(), page.page().getHeight(), page.density());
        } finally {
            sheet.dispose();
        }
        BufferedImage screen = painted(page);
        RasterChecks.assertPixels(expected, screen, "Canvas rendering");
    }
}
