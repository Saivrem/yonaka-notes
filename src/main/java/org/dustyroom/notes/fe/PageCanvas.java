package org.dustyroom.notes.fe;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.StrokeSize;
import org.dustyroom.notes.be.services.InkPen;
import org.dustyroom.notes.be.services.PaperRenderer;

final class PageCanvas extends JComponent implements Scrollable {
    private Notebook notebook;
    private Point previous;
    private int penWidth = StrokeSize.DEFAULT.maximum();
    private int strokeWidth;
    private double previousWidth;
    private boolean nativeInput;
    private boolean eraserSelected;
    private InkPen stroke;

    void setEraser(boolean eraser) {
        eraserSelected = eraser;
    }

    PageCanvas(Notebook notebook) {
        this.notebook = notebook;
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
        addMouseListener(pointer);
        addMouseMotionListener(pointer);
    }

    void setPenWidth(int width) {
        penWidth = width;
    }

    void showNotebook(Notebook notebook) {
        stroke = null;
        previous = null;
        this.notebook = notebook;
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
            stroke = null;
            previous = null;
        }
    }

    BufferedImage page() {
        return notebook.page();
    }

    @Override
    public Dimension getPreferredSize() {
        int width = page().getWidth();
        if (getParent() instanceof JViewport viewport && viewport.getExtentSize().width > 0) {
            width = viewport.getExtentSize().width;
        }
        return new Dimension(width, scaledHeight(width));
    }

    private int scaledHeight(int width) {
        return Math.max(1, (int) Math.round((double) width / page().getWidth() * page().getHeight()));
    }

    double scale() {
        return (double) getWidth() / page().getWidth();
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return 16;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return orientation == SwingConstants.VERTICAL ? visible.height : visible.width;
    }

    void setNativeInput(boolean enabled) {
        nativeInput = enabled;
        stroke = null;
        previous = null;
    }

    void beginStroke(Point point, double pressure) {
        stroke = null;
        previous = null;
        if (isEnabled() && point.x >= 0 && point.x < getWidth()
                && point.y >= 0 && point.y < scaledHeight(getWidth())) {
            stroke = new InkPen(eraserSelected);
            strokeWidth = penWidth;
            previous = pagePoint(point);
            previousWidth = InkPen.diameter(strokeWidth, pressure);
            drawTo(previous, previousWidth);
        }
    }

    void continueStroke(Point point, double pressure) {
        if (previous != null) {
            drawTo(pagePoint(point), InkPen.diameter(strokeWidth, pressure));
        }
    }

    void endStroke(Point point) {
        if (previous != null) {
            drawTo(pagePoint(point), previousWidth);
            finishStroke();
        }
    }

    void finishStroke() {
        if (previous != null) {
            stroke = null;
            previous = null;
            firePropertyChange("ink", false, true);
        }
    }

    private Point pagePoint(Point point) {
        double scale = scale();
        return new Point((int) Math.floor(point.x / scale), (int) Math.floor(point.y / scale));
    }

    private void drawTo(Point next, double width) {
        notebook.stroke(stroke, previous, next, previousWidth, width);
        Rectangle dirty = new Rectangle(previous.x, previous.y, 1, 1);
        dirty.add(new Rectangle(next.x, next.y, 1, 1));
        dirty.grow(strokeWidth / 2 + 1, strokeWidth / 2 + 1);
        double scale = scale();
        int left = (int) Math.floor(dirty.x * scale);
        int top = (int) Math.floor(dirty.y * scale);
        repaint(left, top, (int) Math.ceil(dirty.getMaxX() * scale) - left,
                (int) Math.ceil(dirty.getMaxY() * scale) - top);
        previous = next;
        previousWidth = width;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D sheet = (Graphics2D) graphics.create();
        try {
            sheet.scale(scale(), scale());
            PaperRenderer.paint(sheet, page(), notebook.cachedBackground(notebook.currentIndex()), notebook.paper(notebook.currentIndex()), page().getWidth(), page().getHeight());
        } finally {
            sheet.dispose();
        }
    }
}
