package org.dustyroom.notes.fe;

import lombok.AccessLevel;
import lombok.Getter;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.fe.i18n.UiText;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.util.EnumMap;
import org.dustyroom.notes.be.models.DrawingTool;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.geom.Point2D;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.KeyStroke;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.InkPen;
import org.dustyroom.notes.be.services.PaperRenderer;

final class PageCanvas extends JComponent {
    @Getter(AccessLevel.PACKAGE)
    private Notebook notebook;
    private Point previous;
    static final int DEFAULT_WIDTH = 2;
    private int penWidth = DEFAULT_WIDTH;
    private int strokeWidth;
    private double previousWidth;
    @Getter(AccessLevel.PACKAGE)
    private boolean nativeInput;
    @Getter(AccessLevel.PACKAGE)
    private DrawingTool tool = DrawingTool.PEN;
    private final EnumMap<DrawingTool, Color> colors = new EnumMap<>(DrawingTool.class);
    private final EnumMap<DrawingTool, Integer> opacities = new EnumMap<>(DrawingTool.class);
    private double previousPressure;
    private InkPen stroke;
    private Rectangle strokeBounds;
    private BufferedImage inkSource;
    private BufferedImage inkDisplay;
    private BufferedImage paperSource;
    private BufferedImage paperDisplay;
    @Getter(AccessLevel.PACKAGE)
    private boolean pagePainted;

    final SheetResize resize = new SheetResize(this);
    private final InkSelection selection = new InkSelection();
    @Getter(AccessLevel.PACKAGE)
    private boolean selecting;

    double previewWidth() {
        return InkPen.width(tool, penWidth, 1);
    }

    private Point hover;
    private java.awt.Cursor hiddenCursor;

    void pointerAt(Point2D point) {
        Rectangle old = cursorBounds();
        hover = point == null ? null : new Point((int) Math.round(point.getX()), (int) Math.round(point.getY()));
        Rectangle next = cursorBounds();
        if (!GraphicsEnvironment.isHeadless()) {
            if (next != null && hiddenCursor == null) {
                hiddenCursor = Toolkit.getDefaultToolkit().createCustomCursor(
                        new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB), new Point(), "Ink");
            }
            setCursor(next == null ? null : hiddenCursor);
        }
        if (old != null) {
            repaint(old);
        }
        if (next != null) {
            repaint(next);
        }
    }

    private Rectangle cursorBounds() {
        if (hover == null || selecting || !isEnabled() || !contains(hover)) {
            return null;
        }
        double width = previous == null ? previewWidth() * density() : previousWidth;
        int w = Math.max(1, (int) Math.round(width * scale()));
        int h = Math.max(1, (int) Math.round(width * verticalScale()));
        return new Rectangle(hover.x - w / 2 - 1, hover.y - h / 2 - 1, w + 2, h + 2);
    }

    void selectInk() {
        resize.finish();
        pointerAt(null);
        finishStroke();
        selecting = true;
    }

    Color penColor() {
        return colors.getOrDefault(tool, tool.getDefaultColor());
    }

    void setPenColor(Color color) {
        Color previous = penColor();
        colors.put(tool, color);
        firePropertyChange("penColor", previous, color);
    }

    void setOpacity(int percent) {
        opacities.put(tool, Math.clamp(percent, 0, tool.getMaximumOpacity()));
    }
    final Action undo;
    final Action redo;

    private Action historyAction(String name, int key, int modifiers, boolean forward) {
        Action action = new EditorAction(name, () -> replayInk(forward));
        action.putValue(Action.ACCELERATOR_KEY, KeyStroke.getKeyStroke(key, modifiers));
        UiText.bind(action, "text", target -> {
            target.putValue(Action.NAME, I18n.text(name));
            target.putValue(Action.SHORT_DESCRIPTION, I18n.text(name));
        });
        return action;
    }

    private void replayInk(boolean forward) {
        resize.finish();
        selection.reset();
        if (!notebook.replayActiveInk(forward)) {
            firePropertyChange("historyNavigation", null, forward);
            return;
        }
        inkDisplay = null;
        repaint();
        firePropertyChange("ink", false, true);
    }

    private void updateHistory() {
        boolean available = isEnabled() && stroke == null && !selection.dragging();
        undo.setEnabled(available && notebook.canUndo());
        redo.setEnabled(available && notebook.canRedo());
    }

    int opacity() {
        return opacities.getOrDefault(tool, tool.getDefaultOpacity());
    }

    void selectTool(DrawingTool selected) {
        resize.finish();
        pointerAt(null);
        selecting = false;
        selection.reset();
        updateHistory();
        repaint();
        tool = selected;
    }

    PageCanvas(Notebook notebook) {
        this.notebook = notebook;
        int shortcut = NotebookWindow.menuShortcutMask();
        boolean mac = shortcut == InputEvent.META_DOWN_MASK;
        undo = historyAction("edit.undo", KeyEvent.VK_Z, shortcut, false);
        redo = historyAction("edit.redo", mac ? KeyEvent.VK_Z : KeyEvent.VK_Y,
                mac ? shortcut | InputEvent.SHIFT_DOWN_MASK : shortcut, true);
        addPropertyChangeListener("ink", event -> updateHistory());
        addPropertyChangeListener("page", event -> updateHistory());
        addPropertyChangeListener("enabled", event -> updateHistory());
        addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && !isShowing()) {
                resize.finish();
            }
        });
        updateHistory();
        CanvasPointer pointer = new CanvasPointer(this);
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancelSelection");
        getActionMap().put("cancelSelection", new EditorAction(null, this::cancelSelection));
        addMouseListener(pointer);
        addMouseMotionListener(pointer);
    }

    private void cancelSelection() {
        if (selection.dragging()) {
            selection.cancelDrag();
        } else {
            selection.reset();
        }
        updateHistory();
        repaint();
    }

    void setPenWidth(int width) {
        penWidth = width;
        repaint();
    }

    void showNotebook(Notebook notebook) {
        showNotebook(notebook, true);
    }

    void showNotebook(Notebook notebook, boolean contentChanged) {
        resize.finish();
        pointerAt(null);
        finishStroke();
        selection.reset();
        this.notebook = notebook;
        pagePainted = false;
        paperSource = null;
        paperDisplay = null;
        inkSource = null;
        inkDisplay = null;
        firePropertyChange("page", null, contentChanged);
        revalidate();
        repaint();
    }

    void clearInk() {
        resize.finish();
        finishStroke();
        Rectangle area = selection.bounds();
        if (area.isEmpty()) {
            notebook.clearInk();
        } else {
            notebook.clearInk(area);
            selection.reset();
        }
        inkDisplay = null;
        firePropertyChange("ink", false, true);
        repaint();
    }

    @Override
    public void setEnabled(boolean enabled) {
        pointerAt(null);
        super.setEnabled(enabled);
        if (!enabled) {
            finishStroke();
        }
    }

    BufferedImage page() {
        return notebook.getPage();
    }

    @Override
    public Dimension getPreferredSize() {
        int density = density();
        return new Dimension(Math.ceilDiv(page().getWidth(), density), Math.ceilDiv(page().getHeight(), density));
    }

    int density() {
        return notebook.density(notebook.currentIndex());
    }

    double scale() {
        return (double) getWidth() / page().getWidth();
    }

    private double verticalScale() {
        return (double) getHeight() / page().getHeight();
    }

    void setNativeInput(boolean enabled) {
        nativeInput = enabled;
        finishStroke();
    }

    void beginStroke(Point2D point, double pressure) {
        resize.finish();
        finishStroke();
        if (isEnabled() && point.getX() >= 0 && point.getX() < getWidth()
                && point.getY() >= 0 && point.getY() < getHeight()) {
            if (selecting) {
                selection.press(pagePoint(point));
                updateHistory();
                repaint();
                return;
            }
            notebook.beginGesture();
            Color penColor = penColor();
            Color ink = new Color(penColor.getRed(), penColor.getGreen(), penColor.getBlue(),
                    Math.round(opacity() * 255 / 100f));
            stroke = new InkPen(tool, ink);
            updateHistory();
            strokeWidth = penWidth;
            previous = pagePoint(point);
            previousPressure = pressure;
            previousWidth = stroke.width(strokeWidth, pressure) * density();
            drawTo(previous, pressure);
            pointerAt(point);
        }
    }

    void continueStroke(Point2D point, double pressure) {
        if (selection.dragging()) {
            selection.drag(pagePoint(point), page().getRaster().getBounds());
            repaint();
        } else if (previous != null) {
            Rectangle old = cursorBounds();
            if (old != null) {
                repaint(old);
            }
            drawTo(pagePoint(point), pressure);
            pointerAt(point);
        }
    }

    void endStroke(Point2D point) {
        if (selection.dragging()) {
            selection.drag(pagePoint(point), page().getRaster().getBounds());
            if (selection.release(notebook)) {
                inkDisplay = null;
                firePropertyChange("ink", false, true);
            }
            updateHistory();
            repaint();
        } else if (previous != null) {
            drawTo(pagePoint(point), previousPressure);
            finishStroke();
            pointerAt(point);
        }
    }

    boolean gestureActive() {
        return previous != null || selection.dragging();
    }

    Notebook snapshotForSave() {
        if (previous == null) {
            return notebook.snapshot();
        }
        // Commit the part already on paper and keep tracking the same pen contact.
        notebook.finishGesture();
        Notebook snapshot = notebook.snapshot();
        notebook.beginGesture();
        return snapshot;
    }

    void finishStroke() {
        if (selection.dragging()) {
            selection.cancelDrag();
            updateHistory();
            repaint();
        }
        if (previous != null) {
            stroke = null;
            previous = null;
            notebook.finishGesture();
            firePropertyChange("ink", null, strokeBounds);
            strokeBounds = null;
        }
    }

    private Point pagePoint(Point2D point) {
        double scale = scale();
        return new Point((int) Math.floor(point.getX() / scale), (int) Math.floor(point.getY() / verticalScale()));
    }

    private void drawTo(Point next, double pressure) {
        double width = stroke.width(strokeWidth, pressure) * density();
        stroke.setSegmentPressure(previousPressure, pressure);
        notebook.stroke(stroke, previous, next, previousWidth, width);
        Rectangle dirty = new Rectangle(previous.x, previous.y, 1, 1);
        dirty.add(new Rectangle(next.x, next.y, 1, 1));
        int margin = (int) Math.ceil(Math.max(previousWidth, width) / 2) + 1;
        dirty.grow(margin, margin);
        if (strokeBounds == null) {
            strokeBounds = new Rectangle(dirty);
        } else {
            strokeBounds.add(dirty);
        }
        if (inkDisplay != null && inkSource == page()) {
            updateDisplay(inkSource, inkDisplay, dirty);
        }
        double scale = scale();
        int left = (int) Math.floor(dirty.x * scale);
        int top = (int) Math.floor(dirty.y * verticalScale());
        repaint(left, top, (int) Math.ceil(dirty.getMaxX() * scale) - left,
                (int) Math.ceil(dirty.getMaxY() * verticalScale()) - top);
        previous = next;
        previousWidth = width;
        previousPressure = pressure;
    }

    private static void updateDisplay(BufferedImage source, BufferedImage display, Rectangle region) {
        Rectangle area = region.intersection(source.getRaster().getBounds());
        if (area.isEmpty()) {
            return;
        }
        Graphics2D graphics = display.createGraphics();
        try {
            graphics.setComposite(AlphaComposite.Src);
            graphics.drawImage(source.getSubimage(area.x, area.y, area.width, area.height), area.x, area.y, null);
        } finally {
            graphics.dispose();
        }
    }

    private static BufferedImage displayCopy(BufferedImage source) {
        int type = source.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB_PRE : BufferedImage.TYPE_INT_RGB;
        BufferedImage copy = new BufferedImage(source.getWidth(), source.getHeight(), type);
        updateDisplay(source, copy, source.getRaster().getBounds());
        return copy;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        resize.paint((Graphics2D) graphics, this::paintDocument);
        Rectangle cursor = cursorBounds();
        if (cursor != null) {
            graphics.setColor(Color.WHITE);
            graphics.fillOval(cursor.x, cursor.y, cursor.width, cursor.height);
            graphics.setColor(Color.DARK_GRAY);
            graphics.fillOval(cursor.x + 1, cursor.y + 1, cursor.width - 2, cursor.height - 2);
        }
        if (selecting) {
            Graphics2D overlay = (Graphics2D) graphics.create();
            try {
                selection.paintFrame(overlay, scale(), verticalScale());
            } finally {
                overlay.dispose();
            }
        }
        if (!pagePainted && !isPaintingForPrint() && graphics.hitClip(0, 0, getWidth(), getHeight())) {
            pagePainted = true;
            firePropertyChange("pagePainted", false, true);
        }
    }

    private void paintDocument(Graphics2D graphics) {
        Graphics2D sheet = (Graphics2D) graphics.create();
        try {
            sheet.scale(scale(), verticalScale());
            BufferedImage background = notebook.cachedBackground(notebook.currentIndex());
            if (paperSource != background) {
                paperSource = background;
                paperDisplay = background == null ? null : displayCopy(background);
            }
            PaperRenderer.paintBackground(sheet, paperDisplay,
                    notebook.paper(notebook.currentIndex()), page().getWidth(), page().getHeight(), density());
            if (selecting) {
                selection.paintInk(sheet, page());
            } else {
                if (inkDisplay == null || inkSource != page()) {
                    inkSource = page();
                    inkDisplay = displayCopy(inkSource);
                }
                sheet.drawImage(inkDisplay, 0, 0, null);
            }
        } finally {
            sheet.dispose();
        }
    }

}
