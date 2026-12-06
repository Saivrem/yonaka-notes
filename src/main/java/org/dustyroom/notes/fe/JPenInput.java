package org.dustyroom.notes.fe;

import java.awt.Point;
import java.awt.Window;
import java.awt.geom.Point2D;
import java.util.List;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import jpen.PKind;
import jpen.PLevel;
import jpen.PLevelEvent;
import jpen.PenEvent;
import jpen.PenManager;
import jpen.PenProvider;
import jpen.event.PenAdapter;
import jpen.owner.PenClip;
import jpen.owner.PenOwner;
import jpen.owner.ScreenPenOwner;
import jpen.provider.osx.CocoaProvider;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

@RequiredArgsConstructor
final class JPenInput extends PenAdapter implements PenOwner {
    private final PageCanvas canvas;
    private final CocoaProvider.Constructor cocoa = new CocoaProvider.Constructor();
    @Setter
    private PenManagerHandle penManagerHandle;
    private PenManager manager;
    private CocoaProvider provider;
    private boolean contact;
    private boolean cursorContact;
    private Point2D lastContact;

    void attach() {
        manager = new PenManager(this);
        provider = manager.getProvider(CocoaProvider.class);
        if (provider == null) {
            throw new IllegalStateException("JPen Cocoa provider unavailable", cocoa.getConstructionException());
        }
        manager.pen.levelEmulator.setPressureTriggerForLeftCursorButton(1);
        manager.pen.addListener(this);
        penManagerHandle.setPenManagerPaused(false);
        canvas.setNativeInput(true);
    }

    void detach() {
        if (manager == null) {
            return;
        }
        manager.pen.removeListener(this);
        penManagerHandle.setPenManagerPaused(true);
        try {
            if (provider != null) {
                provider.dispose();
            }
        } finally {
            manager.pen.close();
            manager = null;
            canvas.setNativeInput(false);
        }
    }

    @Override
    public void penLevelEvent(PLevelEvent event) {
        double x = event.pen.getLevelValue(PLevel.Type.X);
        double y = event.pen.getLevelValue(PLevel.Type.Y);
        double pressure = event.pen.getLevelValue(PLevel.Type.PRESSURE);
        // JPen keeps the previous pen kind while a button is held, even for a different device.
        int source = event.getDevice().getKindTypeNumber();
        if (source == PKind.Type.IGNORE.ordinal()) {
            source = event.pen.getKind().typeNumber;
        }
        boolean cursor = source == PKind.Type.CURSOR.ordinal();
        boolean allowed = Boolean.TRUE.equals(penManagerHandle.retrievePenEventTag(event));
        SwingUtilities.invokeLater(() -> {
            if (manager == null) {
                return;
            }
            if (!allowed || !acceptsInput()) {
                contact = pressure > 0;
                cursorContact = cursor;
                lastContact = null;
                canvas.finishStroke();
                canvas.pointerAt(null);
                return;
            }
            Point origin = canvas.getRootPane().getLocationOnScreen();
            sample(new Point2D.Double(x - origin.x, y - origin.y), cursor, pressure);
        });
    }

    void sample(Point2D position, boolean cursor, double pressure) {
        boolean pressed = pressure > 0;
        if (contact && cursor != cursorContact) {
            if (!pressed) {
                return;
            }
            if (lastContact != null) {
                TabletInput.route(canvas, lastContact, PenPhase.UP, true, Double.NaN);
            }
            contact = false;
        }
        PenPhase phase = PenPhase.MOVE;
        if (pressed && !contact) {
            phase = PenPhase.DOWN;
        } else if (!pressed && contact) {
            phase = PenPhase.UP;
        }
        TabletInput.route(canvas, position, phase, pressed || contact, cursor ? Double.NaN : pressure);
        contact = pressed;
        cursorContact = cursor;
        lastContact = pressed ? position : null;
    }

    private boolean acceptsInput() {
        Window window = SwingUtilities.getWindowAncestor(canvas);
        return window != null && window.isFocused() && canvas.isShowing() && canvas.isEnabled()
                && MenuSelectionManager.defaultManager().getSelectedPath().length == 0;
    }

    @Override
    public Object evalPenEventTag(PenEvent event) {
        // Cocoa schedules on the EDT, while JPen later delivers the buffered sample on its pen thread.
        return acceptsInput();
    }

    @Override
    public List<PenProvider.Constructor> getPenProviderConstructors() {
        return List.of(cocoa);
    }

    @Override
    public PenClip getPenClip() {
        return ScreenPenOwner.getInstance().getPenClip();
    }

    @Override
    public boolean isDraggingOut() {
        return false;
    }

    @Override
    public boolean enforceSinglePenManager() {
        return false;
    }
}
