package org.dustyroom.notes.fe;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.InkPen;

final class PageCanvas extends JComponent {
    private Notebook notebook;
    private Point previous;
    private int penWidth = InkPen.DEFAULT_WIDTH;
    private int strokeWidth;

    PageCanvas(Notebook notebook) {
        this.notebook = notebook;
        MouseAdapter pointer = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                if (isEnabled() && SwingUtilities.isLeftMouseButton(event) && pageBounds().contains(event.getPoint())) {
                    strokeWidth = penWidth;
                    previous = pagePoint(event);
                    drawTo(previous);
                }
            }

            @Override
            public void mouseDragged(MouseEvent event) {
                if (previous != null && (event.getModifiersEx() & MouseEvent.BUTTON1_DOWN_MASK) != 0) {
                    drawTo(pagePoint(event));
                }
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                if (previous != null && SwingUtilities.isLeftMouseButton(event)) {
                    drawTo(pagePoint(event));
                    previous = null;
                    firePropertyChange("ink", false, true);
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
            previous = null;
        }
    }

    BufferedImage page() {
        return notebook.page();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(page().getWidth(), page().getHeight());
    }

    private Rectangle pageBounds() {
        int width = page().getWidth();
        int height = page().getHeight();
        return new Rectangle(Math.max(0, (getWidth() - width) / 2),
                Math.max(0, (getHeight() - height) / 2), width, height);
    }

    private Point pagePoint(MouseEvent event) {
        Rectangle bounds = pageBounds();
        return new Point(event.getX() - bounds.x, event.getY() - bounds.y);
    }

    private void drawTo(Point next) {
        notebook.draw(previous, next, strokeWidth);
        Rectangle bounds = pageBounds();
        Rectangle dirty = new Rectangle(previous.x, previous.y, 1, 1);
        dirty.add(new Rectangle(next.x, next.y, 1, 1));
        dirty.grow(strokeWidth / 2 + 1, strokeWidth / 2 + 1);
        dirty.translate(bounds.x, bounds.y);
        repaint(dirty);
        previous = next;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Rectangle bounds = pageBounds();
        graphics.drawImage(page(), bounds.x, bounds.y, this);
    }
}
