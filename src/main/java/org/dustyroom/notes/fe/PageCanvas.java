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

    PageCanvas(Notebook notebook) {
        this.notebook = notebook;
        MouseAdapter pointer = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                if (SwingUtilities.isLeftMouseButton(event) && pageBounds().contains(event.getPoint())) {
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
                }
            }
        };
        addMouseListener(pointer);
        addMouseMotionListener(pointer);
    }

    void showNotebook(Notebook notebook) {
        previous = null;
        this.notebook = notebook;
        revalidate();
        repaint();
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
        InkPen.draw(page(), previous, next);
        Rectangle bounds = pageBounds();
        repaint(bounds.x + Math.min(previous.x, next.x), bounds.y + Math.min(previous.y, next.y),
                Math.abs(previous.x - next.x) + 1, Math.abs(previous.y - next.y) + 1);
        previous = next;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Rectangle bounds = pageBounds();
        graphics.drawImage(page(), bounds.x, bounds.y, this);
    }
}
