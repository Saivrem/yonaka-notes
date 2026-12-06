package org.dustyroom.notes.fe;

import lombok.AccessLevel;
import lombok.Getter;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.Point;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.JPanel;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

/** The canvas itself covers only the writable raster. The surrounding panel owns its margins. */
final class PageWorkspace extends JPanel implements Scrollable {

    private static final int MARGIN = 9;
    private final PageCanvas page;
    @Getter(AccessLevel.PACKAGE)
    private ZoomMode mode = ZoomMode.FIT_WIDTH;
    @Getter(AccessLevel.PACKAGE)
    private int percent = 100;

    PageWorkspace(PageCanvas page) {
        super(null);
        this.page = page;
        add(page);
        page.addPropertyChangeListener("page", event -> {
            revalidate();
            repaint();
        });
    }

    void setZoom(ZoomMode mode, int percent) {
        if (percent < 1 || percent > 1600) {
            throw new IllegalArgumentException("Zoom must be between 1% and 1600%");
        }
        page.resize.finish();
        page.finishStroke();
        this.mode = mode;
        this.percent = percent;
        revalidate();
        repaint();
        firePropertyChange("zoom", false, true);
    }

    void stepZoom(double steps, Point pointer) {
        if (!(getParent() instanceof JViewport viewport) || page.getWidth() == 0 || page.getHeight() == 0 || steps == 0) {
            return;
        }
        Point anchor = pointer;
        if (anchor == null) {
            anchor = new Point(viewport.getWidth() / 2, viewport.getHeight() / 2);
        }
        Point before = SwingUtilities.convertPoint(viewport, anchor, page);
        double fractionX = (double) before.x / page.getWidth();
        double fractionY = (double) before.y / page.getHeight();
        double current = displayScale() * 100;
        double change = current * (Math.pow(1.2, steps) - 1);
        int next = Math.clamp(Math.round(current + Math.copySign(Math.max(1, Math.abs(change)), steps)), 1, 1600);

        setZoom(ZoomMode.MANUAL, next);
        JScrollPane scroll = (JScrollPane) viewport.getParent();
        scroll.doLayout();
        viewport.doLayout();
        doLayout();

        int x = page.getX() + (int) Math.round(fractionX * page.getWidth()) - anchor.x;
        int y = page.getY() + (int) Math.round(fractionY * page.getHeight()) - anchor.y;
        viewport.setViewPosition(new Point(Math.clamp(x, 0, Math.max(0, getWidth() - viewport.getWidth())),
                Math.clamp(y, 0, Math.max(0, getHeight() - viewport.getHeight()))));
    }

    private Dimension sheetSize(Dimension available) {
        int rasterWidth = page.page().getWidth();
        int rasterHeight = page.page().getHeight();
        double byWidth = (double) Math.max(1, available.width - 2 * MARGIN) / rasterWidth;
        double byHeight = (double) Math.max(1, available.height - 2 * MARGIN) / rasterHeight;
        double scale = switch (mode) {
            case FIT_WIDTH -> byWidth;
            case FIT_HEIGHT -> byHeight;
            case FIT_WINDOW -> Math.min(byWidth, byHeight);
            case MANUAL -> percent / (100.0 * page.density());
        };
        int width = Math.max(1, (int) Math.round(rasterWidth * scale));
        int height = Math.max(1, (int) Math.round(rasterHeight * scale));
        return new Dimension(width, height);
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension extent = getPreferredScrollableViewportSize();
        if (getParent() instanceof JViewport viewport && viewport.getWidth() > 0) {
            extent = viewport.getExtentSize();
        }
        Dimension sheet = sheetSize(extent);
        return new Dimension(sheet.width + 2 * MARGIN, sheet.height + 2 * MARGIN);
    }

    @Override
    public void doLayout() {
        Dimension sheet = sheetSize(getSize());

        int x = Math.max(MARGIN, (getWidth() - sheet.width) / 2);
        int y = Math.max(MARGIN, (getHeight() - sheet.height) / 2);
        if (page.getX() != x || page.getY() != y || page.getWidth() != sheet.width || page.getHeight() != sheet.height) {
            page.finishStroke();
        }
        page.setBounds(x, y, sheet.width, sheet.height);
        firePropertyChange("displayScale", null, displayScale());
    }

    double displayScale() {
        return page.scale() * page.density();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Color border = UIManager.getColor("Separator.foreground");
        graphics.setColor(border == null ? getForeground() : border);
        graphics.drawRect(page.getX() - 1, page.getY() - 1, page.getWidth() + 1, page.getHeight() + 1);
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        Dimension sheet = page.getPreferredSize();
        return new Dimension(sheet.width + 2 * MARGIN, sheet.height + 2 * MARGIN);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return (mode == ZoomMode.FIT_WIDTH || mode == ZoomMode.FIT_WINDOW) || getParent() instanceof JViewport viewport
                && getPreferredSize().width <= viewport.getWidth();
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return (mode == ZoomMode.FIT_HEIGHT || mode == ZoomMode.FIT_WINDOW) || getParent() instanceof JViewport viewport
                && getPreferredSize().height <= viewport.getHeight();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return 16;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return orientation == SwingConstants.VERTICAL ? visible.height : visible.width;
    }
}
