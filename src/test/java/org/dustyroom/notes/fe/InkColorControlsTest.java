package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import javax.swing.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InkColorControlsTest extends EditorTestBase {
    @Test
    void toolbarSettingsApplyAtPenDownAndSurviveErasing() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            installEditor(root);
            PageCanvas page = EditorComponents.find(root, PageCanvas.class);
            page.setSize(page.getPreferredSize());
            assertEquals(100, page.opacity());
            button(root, "Red").doClick();
            page.beginStroke(new Point(10, 10), 1);
            button(root, "Blue").doClick();
            page.setOpacity(50);
            page.endStroke(new Point(30, 10));
            assertEquals(new Color(159, 66, 58).getRGB(), page.page().getRGB(50, 20));
            Point dot = new Point(20, 30);
            page.beginStroke(dot, 1);
            page.endStroke(dot);
            int blue = page.page().getRGB(40, 60);
            assertEquals(128, blue >>> 24);
            assertTrue((blue & 255) > (blue >> 16 & 255));
            button(root, "Eraser").doClick();
            page.beginStroke(dot, 1);
            page.endStroke(dot);
            assertEquals(0, page.page().getRGB(40, 60));
            button(root, "Pen").doClick();
            page.beginStroke(dot, 1);
            page.endStroke(dot);
            assertEquals(blue, page.page().getRGB(40, 60));
            page.undo.actionPerformed(null);
            page.setOpacity(0);
            page.beginStroke(dot, 1);
            page.endStroke(dot);
            assertEquals(0, page.page().getRGB(40, 60));
            assertTrue(page.redo.isEnabled());
        });
    }

    static AbstractButton button(Container root, String name) {
        Component[] children = root instanceof JMenu menu ? menu.getMenuComponents() : root.getComponents();
        for (Component child : children) {
            if (child instanceof JButton picker && picker.getComponentPopupMenu() != null) {
                AbstractButton found = button(picker.getComponentPopupMenu(), name);
                if (found != null) {
                    return found;
                }
            }
            if (child instanceof AbstractButton item && name.equals(item.getAccessibleContext().getAccessibleName())) {
                return item;
            }
            if (child instanceof Container nested) {
                AbstractButton found = button(nested, name);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
