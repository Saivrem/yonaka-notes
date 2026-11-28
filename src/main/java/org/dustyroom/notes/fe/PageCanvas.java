package org.dustyroom.notes.fe;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.geom.Point2D;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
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
        stroke = null;
        previous = null;
    }

    void beginStroke(Point2D point, double pressure) {
        stroke = null;
        previous = null;
        if (isEnabled() && point.getX() >= 0 && point.getX() < getWidth()
                && point.getY() >= 0 && point.getY() < getHeight()) {
            stroke = new InkPen(eraserSelected);
            strokeWidth = penWidth;
            previous = pagePoint(point);
            previousWidth = InkPen.diameter(strokeWidth, pressure) * density();
            drawTo(previous, previousWidth);
        }
    }

    void continueStroke(Point2D point, double pressure) {
        if (previous != null) {
            drawTo(pagePoint(point), InkPen.diameter(strokeWidth, pressure) * density());
        }
    }

    void endStroke(Point2D point) {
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

    private Point pagePoint(Point2D point) {
        double scale = scale();
        return new Point((int) Math.floor(point.getX() / scale), (int) Math.floor(point.getY() / verticalScale()));
    }

    private void drawTo(Point next, double width) {
        notebook.stroke(stroke, previous, next, previousWidth, width);
        Rectangle dirty = new Rectangle(previous.x, previous.y, 1, 1);
        dirty.add(new Rectangle(next.x, next.y, 1, 1));
        dirty.grow(strokeWidth * density() / 2 + 1, strokeWidth * density() / 2 + 1);
        double scale = scale();
        int left = (int) Math.floor(dirty.x * scale);
        int top = (int) Math.floor(dirty.y * verticalScale());
        repaint(left, top, (int) Math.ceil(dirty.getMaxX() * scale) - left,
                (int) Math.ceil(dirty.getMaxY() * verticalScale()) - top);
        previous = next;
        previousWidth = width;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D sheet = (Graphics2D) graphics.create();
        try {
            sheet.scale(scale(), verticalScale());
            PaperRenderer.paint(sheet, page(), notebook.cachedBackground(notebook.currentIndex()), notebook.paper(notebook.currentIndex()), page().getWidth(), page().getHeight(), density());
        } finally {
            sheet.dispose();
        }
    }
}
