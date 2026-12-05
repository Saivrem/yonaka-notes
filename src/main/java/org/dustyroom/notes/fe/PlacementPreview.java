package org.dustyroom.notes.fe;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import javax.swing.*;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.models.ImagePlacement;
import org.dustyroom.notes.be.services.PaperRenderer;

final class PlacementPreview extends JPanel {
    private final ImageAdjustment editor;
    private final BufferedImage source;
    private final BufferedImage ink;

    private Point anchor;
    private ImagePlacement start;

    PlacementPreview(ImageAdjustment editor, BufferedImage source, BufferedImage ink) {
        this.editor = editor;
        this.source = source;
        this.ink = ink;
        setPreferredSize(new Dimension(520, 310));
        setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        setToolTipText(I18n.text("image.drag"));
        enableEvents(AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK);
    }

    @Override
    protected void processMouseEvent(MouseEvent event) {
        if (event.getID() == MouseEvent.MOUSE_PRESSED && SwingUtilities.isLeftMouseButton(event)
                && getSheetBounds().contains(event.getPoint())) {
            anchor = event.getPoint();
            start = editor.getPlacement();
        } else if (event.getID() == MouseEvent.MOUSE_RELEASED) {
            anchor = null;
        }
        super.processMouseEvent(event);
    }

    @Override
    protected void processMouseMotionEvent(MouseEvent event) {
        if (event.getID() == MouseEvent.MOUSE_DRAGGED && anchor != null) {
            Rectangle sheet = getSheetBounds();
            long dx = Math.round((event.getX() - anchor.x) * (double) ink.getWidth() / sheet.width);
            long dy = Math.round((event.getY() - anchor.y) * (double) ink.getHeight() / sheet.height);
            editor.setPosition(Math.clamp(start.getX() + dx, Integer.MIN_VALUE, Integer.MAX_VALUE),
                    Math.clamp(start.getY() + dy, Integer.MIN_VALUE, Integer.MAX_VALUE));
        }
        super.processMouseMotionEvent(event);
    }

    private Rectangle getSheetBounds() {
        double fit = Math.min((getWidth() - 8.0) / ink.getWidth(), (getHeight() - 8.0) / ink.getHeight());
        int width = Math.max(1, (int) Math.round(ink.getWidth() * fit));
        int height = Math.max(1, (int) Math.round(ink.getHeight() * fit));
        return new Rectangle((getWidth() - width) / 2, (getHeight() - height) / 2, width, height);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Rectangle sheet = getSheetBounds();
        Graphics2D layers = (Graphics2D) graphics.create(sheet.x, sheet.y, sheet.width, sheet.height);
        try {
            SheetDisplay.paint(layers, sheet.width, sheet.height, display -> {
                display.scale((double) sheet.width / ink.getWidth(), (double) sheet.height / ink.getHeight());
                PaperRenderer.paintImage(display, source, ink.getWidth(), ink.getHeight(), editor.getPlacement());
                display.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                display.drawImage(ink, 0, 0, null);
            });
        } finally {
            layers.dispose();
        }
    }
}
