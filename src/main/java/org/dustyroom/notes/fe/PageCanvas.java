package org.dustyroom.notes.fe;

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
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.KeyStroke;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.StrokeSize;
import org.dustyroom.notes.be.services.InkPen;
import org.dustyroom.notes.be.services.PaperRenderer;

final class PageCanvas extends JComponent {
    private Notebook notebook;
    private Point previous;
    private int penWidth = StrokeSize.DEFAULT.maximum();
    private int strokeWidth;
    private double previousWidth;
    private boolean nativeInput;
    private DrawingTool tool = DrawingTool.PEN;
    private final EnumMap<DrawingTool, Color> colors = new EnumMap<>(DrawingTool.class);
    private final EnumMap<DrawingTool, Integer> opacities = new EnumMap<>(DrawingTool.class);
    private double previousPressure;
    private InkPen stroke;
    private BufferedImage inkSource;
    private BufferedImage inkDisplay;
    private BufferedImage paperSource;
    private BufferedImage paperDisplay;

    private final InkSelection selection = new InkSelection();
    private boolean selecting;

    void selectInk() {
        finishStroke();
        selecting = true;
    }

    Color penColor() {
        return colors.getOrDefault(tool, tool.defaultColor);
    }

    void setPenColor(Color color) {
        colors.put(tool, color);
    }

    void setOpacity(int percent) {
        opacities.put(tool, Math.clamp(percent, 0, tool.maximumOpacity));
    }
    final Action undo;
    final Action redo;

    private Action historyAction(String name, int key, int modifiers, Runnable edit) {
        Action action = new AbstractAction(name) {
            @Override
            public void actionPerformed(ActionEvent event) {
                if (isEnabled()) {
                    selection.reset();
                    edit.run();
                    inkDisplay = null;
                    repaint();
                    PageCanvas.this.firePropertyChange("ink", false, true);
                }
            }
        };
        action.putValue(Action.ACCELERATOR_KEY, KeyStroke.getKeyStroke(key, modifiers));
        action.putValue(Action.SHORT_DESCRIPTION, name);
        return action;
    }

    private void updateHistory() {
        boolean available = isEnabled() && stroke == null && !selection.dragging();
        undo.setEnabled(available && notebook.canUndo());
        redo.setEnabled(available && notebook.canRedo());
    }

    int opacity() {
        return opacities.getOrDefault(tool, tool.defaultOpacity);
    }

    void selectTool(DrawingTool selected) {
        selecting = false;
        selection.reset();
        updateHistory();
        repaint();
        tool = selected;
    }

    PageCanvas(Notebook notebook) {
        this.notebook = notebook;
        int shortcut = GraphicsEnvironment.isHeadless() ? InputEvent.CTRL_DOWN_MASK
                : Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        boolean mac = shortcut == InputEvent.META_DOWN_MASK;
        undo = historyAction("Undo", KeyEvent.VK_Z, shortcut, () -> this.notebook.undo());
        redo = historyAction("Redo", mac ? KeyEvent.VK_Z : KeyEvent.VK_Y,
                mac ? shortcut | InputEvent.SHIFT_DOWN_MASK : shortcut, () -> this.notebook.redo());
        addPropertyChangeListener("ink", event -> updateHistory());
        addPropertyChangeListener("page", event -> updateHistory());
        addPropertyChangeListener("enabled", event -> updateHistory());
        updateHistory();
        MouseAdapter pointer = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                if (!nativeInput && SwingUtilities.isLeftMouseButton(event)) {
                    beginStroke(event.getPoint(), 1);
                }
            }

            @Override
            public void mouseDragged(MouseEvent event) {
                if (!nativeInput && (event.getModifiersEx() & MouseEvent.BUTTON1_DOWN_MASK) != 0) {
                    continueStroke(event.getPoint(), 1);
                }
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                if (!nativeInput && SwingUtilities.isLeftMouseButton(event)) {
                    endStroke(event.getPoint());
                }
            }
        };
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancelSelection");
        getActionMap().put("cancelSelection", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                if (selection.dragging()) {
                    selection.cancelDrag();
                } else {
                    selection.reset();
                }
                updateHistory();
                repaint();
            }
        });
        addMouseListener(pointer);
        addMouseMotionListener(pointer);
    }

    void setPenWidth(int width) {
        penWidth = width;
    }

    void showNotebook(Notebook notebook) {
        finishStroke();
        selection.reset();
        this.notebook = notebook;
        paperSource = null;
        paperDisplay = null;
        inkSource = null;
        inkDisplay = null;
        firePropertyChange("page", false, true);
        revalidate();
        repaint();
    }

    Notebook notebook() {
        return notebook;
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (!enabled) {
            finishStroke();
        }
    }

    BufferedImage page() {
        return notebook.page();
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
        }
    }

    void continueStroke(Point2D point, double pressure) {
        if (selection.dragging()) {
            selection.drag(pagePoint(point), page().getRaster().getBounds());
            repaint();
        } else if (previous != null) {
            drawTo(pagePoint(point), pressure);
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
        }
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
            firePropertyChange("ink", false, true);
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
        if (selecting) {
            Graphics2D overlay = (Graphics2D) graphics.create();
            try {
                selection.paintFrame(overlay, scale(), verticalScale());
            } finally {
                overlay.dispose();
            }
        }
    }
}
