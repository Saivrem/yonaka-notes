package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;

/** Reuses the first exact dark viewport while the window and its fitted sheet are resizing. */
final class SheetResize {
    private static final long MAX_PIXELS = 8L * 1024 * 1024;
    private final PageCanvas page;
    private final Timer settled;
    private Rectangle lastWindow;
    private Rectangle startWindow;
    private Rectangle previousStart;
    private Rectangle desktop;
    private Dimension lastSheet;
    private Rectangle lastView;

    private BufferedImage image;
    private Dimension sheet;
    private Rectangle view;
    private AffineTransform device;
    private AffineTransform imageToPage;
    private Color paper;
    private GraphicsConfiguration screen;
    private boolean previewDrawn;

    SheetResize(PageCanvas page) {
        this.page = page;
        settled = new Timer(48, event -> finish());
        settled.setRepeats(false);
    }

    void finish() {
        if (image == null) {
            return;
        }
        settled.stop();
        image = null;
        previousStart = startWindow;
        desktop = null;
        if (previewDrawn) {
            previewDrawn = false;
            page.repaint();
        }
    }

    void paint(Graphics2D target, Consumer<Graphics2D> paintDocument) {
        if (page.isPaintingForPrint()) {
            SheetDisplay.paint(target, page.getWidth(), page.getHeight(), paintDocument);
            return;
        }
        JRootPane root = page.getRootPane();
        Color color = UIManager.getColor("Notes.darkPaper");
        if (root == null || color == null || !page.isEnabled() || page.isSelecting() || page.gestureActive()) {
            finish();
            lastWindow = null;
            SheetDisplay.paint(target, page.getWidth(), page.getHeight(), paintDocument);
            return;
        }

        Window frame = SwingUtilities.getWindowAncestor(root);
        Rectangle window = root.getBounds();
        if (frame != null) {
            window.setLocation(frame.getX(), frame.getY());
        }
        Rectangle before = lastWindow;
        Dimension size = page.getSize();
        Rectangle viewport = page.getVisibleRect();
        boolean sheetChanged = !size.equals(lastSheet);
        boolean resizing = before != null && (window.width != before.width || window.height != before.height)
                && sheetChanged;
        boolean scrolled = lastView != null && (viewport.x != lastView.x || viewport.y != lastView.y);
        lastWindow = window;
        lastSheet = size;
        lastView = viewport;

        AffineTransform transform = target.getTransform();
        if (image != null && (!color.equals(paper) || screen != page.getGraphicsConfiguration()
                || transform.getScaleX() != device.getScaleX() || transform.getScaleY() != device.getScaleY()
                || transform.getShearX() != 0 || transform.getShearY() != 0
                || (!resizing && (sheetChanged || scrolled)))) {
            finish();
        }

        Rectangle damage = SheetDisplay.damage(target, size.width, size.height);
        if (damage.isEmpty()) {
            return;
        }
        Rectangle pixels = transform.createTransformedShape(damage).getBounds();
        if (resizing && image != null) {
            double scaleX = (double) size.width / sheet.width;
            double scaleY = (double) size.height / sheet.height;
            AffineTransform toDevice = new AffineTransform(transform);
            toDevice.scale(scaleX, scaleY);
            Rectangle overlap = coveredPixels(toDevice, pixels);
            if (!overlap.isEmpty()) {
                paintPreview(target, scaleX, scaleY);
                for (Rectangle strip : SwingUtilities.computeDifference(pixels, overlap)) {
                    SheetDisplay.paintDark(target, damage, strip, color, paintDocument);
                }
                previewDrawn = true;
                if (atEndpoint(frame, window)) {
                    finish();
                } else {
                    settled.restart();
                }
                return;
            }
        }

        BufferedImage exact = SheetDisplay.paintDark(target, damage, pixels, color, paintDocument);
        if (resizing && exact != null && damage.equals(viewport) && (long) pixels.width * pixels.height <= MAX_PIXELS
                && transform.getScaleX() > 0 && transform.getScaleY() > 0
                && transform.getShearX() == 0 && transform.getShearY() == 0) {
            if (image == null) {
                startWindow = before;
            }
            image = exact;
            sheet = size;
            view = viewport;
            device = transform;
            double sx = transform.getScaleX();
            double sy = transform.getScaleY();
            imageToPage = new AffineTransform(1 / sx, 0, 0, 1 / sy,
                    (pixels.x - transform.getTranslateX()) / sx, (pixels.y - transform.getTranslateY()) / sy);
            paper = color;
            screen = page.getGraphicsConfiguration();
            settled.restart();
        }
    }

    private boolean atEndpoint(Window frame, Rectangle window) {
        if (window.equals(startWindow) || window.equals(previousStart)) {
            return true;
        }
        if (frame == null) {
            return false;
        }
        if (desktop == null) {
            GraphicsConfiguration config = frame.getGraphicsConfiguration();
            Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(config);
            desktop = config.getBounds();
            desktop.x += insets.left;
            desktop.y += insets.top;
            desktop.width -= insets.left + insets.right;
            desktop.height -= insets.top + insets.bottom;
        }
        return desktop.equals(frame.getBounds());
    }

    private Rectangle coveredPixels(AffineTransform toDevice, Rectangle pixels) {
        Rectangle2D covered = toDevice.createTransformedShape(view).getBounds2D().createIntersection(pixels);
        int left = (int) Math.ceil(covered.getMinX());
        int top = (int) Math.ceil(covered.getMinY());
        return new Rectangle(left, top, (int) Math.floor(covered.getMaxX()) - left,
                (int) Math.floor(covered.getMaxY()) - top);
    }

    private void paintPreview(Graphics2D target, double scaleX, double scaleY) {
        Graphics2D graphics = (Graphics2D) target.create();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            AffineTransform placement = AffineTransform.getScaleInstance(scaleX, scaleY);
            placement.concatenate(imageToPage);
            graphics.drawImage(image, placement, null);
        } finally {
            graphics.dispose();
        }
    }
}
