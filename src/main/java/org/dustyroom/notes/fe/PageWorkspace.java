package org.dustyroom.notes.fe;

import lombok.AccessLevel;
import lombok.Getter;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Rectangle;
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

    private Dimension sheetSize(Dimension available) {
        int rasterWidth = page.page().getWidth();
        int rasterHeight = page.page().getHeight();
        double scale = percent / (100.0 * page.density());
        if (mode != ZoomMode.MANUAL) {
            scale = (double) Math.max(1, available.width - 2 * MARGIN) / rasterWidth;
            if (mode == ZoomMode.FIT_WINDOW) {
                scale = Math.min(scale, (double) Math.max(1, available.height - 2 * MARGIN) / rasterHeight);
            }
        }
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
        return mode != ZoomMode.MANUAL || getParent() instanceof JViewport viewport
                && getPreferredSize().width <= viewport.getWidth();
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return mode == ZoomMode.FIT_WINDOW || getParent() instanceof JViewport viewport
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
