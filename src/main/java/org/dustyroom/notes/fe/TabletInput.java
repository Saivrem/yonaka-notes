package org.dustyroom.notes.fe;

import com.formdev.flatlaf.util.SystemInfo;
import lombok.RequiredArgsConstructor;
import lombok.AccessLevel;

import java.awt.Component;
import java.awt.Point;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import javax.swing.JFrame;
import javax.swing.JRootPane;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import org.lecturestudio.stylus.StylusAxesData;
import org.lecturestudio.stylus.StylusButton;
import org.lecturestudio.stylus.StylusCursor;
import org.lecturestudio.stylus.StylusEvent;
import org.lecturestudio.stylus.StylusListener;
import org.lecturestudio.stylus.StylusManager;

@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class TabletInput extends WindowAdapter implements StylusListener {

    // Required by Stylus 0.3.0: its JNI attach/detach methods store their listener handle here.
    private long nativeHandle;
    private final JFrame window;
    private final PageCanvas canvas;
    private boolean attached;
    private JPenInput jpen;

    @Override
    public void windowOpened(WindowEvent event) {
        if (attached || jpen != null) {
            return;
        }
        try {
            String architecture = System.getProperty("os.arch");
            if (SystemInfo.isMacOS && (SystemInfo.isAARCH64 || "arm64".equalsIgnoreCase(architecture))) {
                jpen = new JPenInput(canvas);
                jpen.attach();
                return;
            }
            if (StylusManager.class.getResource("/" + System.mapLibraryName("stylus")) == null) {
                return;
            }
            System.loadLibrary("jawt");
            StylusManager manager = StylusManager.getInstance();
            manager.attachStylusListener(this, window);
            attached = true;
            manager.enableStylusListener(this, true);
            canvas.setNativeInput(true);
        } catch (LinkageError | RuntimeException failure) {
            if (jpen != null) {
                jpen.detach();
                jpen = null;
            }
            System.getLogger(TabletInput.class.getName()).log(System.Logger.Level.WARNING,
                    "Tablet input unavailable; using mouse input", failure);
        }
    }

    @Override
    public void windowLostFocus(WindowEvent event) {
        canvas.finishStroke();
        canvas.pointerAt(null);
    }

    void detach() {
        window.removeWindowListener(this);
        window.removeWindowFocusListener(this);
        if (jpen != null) {
            jpen.detach();
            jpen = null;
        }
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
        dispatch(event, PenPhase.DOWN);
    }

    @Override
    public void onCursorMove(StylusEvent event) {
        dispatch(event, PenPhase.MOVE);
    }

    @Override
    public void onButtonUp(StylusEvent event) {
        dispatch(event, PenPhase.UP);
    }

    private void dispatch(StylusEvent event, PenPhase phase) {
        boolean contact = event.getButton() == StylusButton.LEFT;
        if (!contact && phase != PenPhase.MOVE) {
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
            route(canvas, new Point2D.Double(rootX, rootY), phase, contact, pressure);
        });
    }

    static void route(PageCanvas canvas, Point2D position, PenPhase phase, boolean contact, double pressure) {
        // A heavyweight menu reports coordinates relative to its own window.
        if (MenuSelectionManager.defaultManager().getSelectedPath().length > 0) {
            canvas.finishStroke();
            canvas.pointerAt(null);
            return;
        }

        JRootPane root = canvas.getRootPane();
        Point origin = SwingUtilities.convertPoint(canvas, 0, 0, root);
        Point2D local = new Point2D.Double(position.getX() - origin.x, position.getY() - origin.y);
        if (!contact || phase == PenPhase.DOWN) {
            int x = (int) Math.floor(position.getX());
            int y = (int) Math.floor(position.getY());
            Component hit = SwingUtilities.getDeepestComponentAt(root, x, y);
            if (!contact || hit != canvas) {
                canvas.pointerAt(hit == canvas ? local : null);
                return;
            }
        }

        switch (phase) {
            case DOWN -> canvas.beginStroke(local, pressure);
            case MOVE -> canvas.continueStroke(local, pressure);
            case UP -> canvas.endStroke(local);
        }
    }
}
