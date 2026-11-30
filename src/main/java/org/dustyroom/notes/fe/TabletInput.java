package org.dustyroom.notes.fe;

import java.awt.Component;
import java.awt.Point;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import org.lecturestudio.stylus.StylusAxesData;
import org.lecturestudio.stylus.StylusButton;
import org.lecturestudio.stylus.StylusCursor;
import org.lecturestudio.stylus.StylusEvent;
import org.lecturestudio.stylus.StylusListener;
import org.lecturestudio.stylus.StylusManager;

final class TabletInput extends WindowAdapter implements StylusListener {
    private enum Phase { DOWN, MOVE, UP }

    // Required by Stylus 0.3.0: its JNI attach/detach methods store their listener handle here.
    private long nativeHandle;
    private final JFrame window;
    private final PageCanvas canvas;
    private boolean attached;

    TabletInput(JFrame window, PageCanvas canvas) {
        this.window = window;
        this.canvas = canvas;
    }

    @Override
    public void windowOpened(WindowEvent event) {
        if (StylusManager.class.getResource("/" + System.mapLibraryName("stylus")) == null) {
            return;
        }
        try {
            System.loadLibrary("jawt");
            StylusManager manager = StylusManager.getInstance();
            manager.attachStylusListener(this, window);
            attached = true;
            manager.enableStylusListener(this, true);
            canvas.setNativeInput(true);
        } catch (LinkageError | RuntimeException failure) {
            System.getLogger(TabletInput.class.getName()).log(System.Logger.Level.WARNING,
                    "Tablet input unavailable; using mouse input", failure);
        }
    }

    @Override
    public void windowLostFocus(WindowEvent event) {
        canvas.finishStroke();
    }

    void detach() {
        window.removeWindowListener(this);
        window.removeWindowFocusListener(this);
        if (!attached) {
            return;
        }
        attached = false;
        canvas.setNativeInput(false);
        StylusManager manager = StylusManager.getInstance();
        try {
            manager.enableStylusListener(this, false);
        } finally {
            manager.detachStylusListener(this, window);
        }
    }

    @Override
    public void onCursorChange(StylusEvent event) {
        // Proximity alone does not apply ink.
    }

    @Override
    public void onButtonDown(StylusEvent event) {
        dispatch(event, Phase.DOWN);
    }

    @Override
    public void onCursorMove(StylusEvent event) {
        dispatch(event, Phase.MOVE);
    }

    @Override
    public void onButtonUp(StylusEvent event) {
        dispatch(event, Phase.UP);
    }

    private void dispatch(StylusEvent event, Phase phase) {
        boolean contact = event.getButton() == StylusButton.LEFT;
        if (!contact && phase != Phase.MOVE) {
            return;
        }
        StylusAxesData axes = event.getAxesData();
        double x = axes.getX();
        double y = axes.getY();
        double pressure = event.getCursor() == StylusCursor.MOUSE ? Double.NaN : axes.getPressure();
        SwingUtilities.invokeLater(() -> {
            if (!attached || !window.isFocused() || !canvas.isShowing() || !canvas.isEnabled()) {
                return;
            }
            AffineTransform scale = canvas.getGraphicsConfiguration().getDefaultTransform();
            double rootX = x / scale.getScaleX();
            double rootY = y / scale.getScaleY();
            Point root = new Point((int) Math.floor(rootX), (int) Math.floor(rootY));
            Point origin = SwingUtilities.convertPoint(canvas, 0, 0, window.getRootPane());
            Point2D local = new Point2D.Double(rootX - origin.x, rootY - origin.y);
            if (!contact) {
                Component hit = SwingUtilities.getDeepestComponentAt(window.getRootPane(), root.x, root.y);
                canvas.pointerAt(hit == canvas ? local : null);
                return;
            }
            switch (phase) {
                case DOWN -> {
                    Component hit = SwingUtilities.getDeepestComponentAt(window.getRootPane(), root.x, root.y);
                    if (hit == canvas) {
                        canvas.beginStroke(local, pressure);
                    }
                }
                case MOVE -> canvas.continueStroke(local, pressure);
                case UP -> canvas.endStroke(local);
            }
        });
    }
}
