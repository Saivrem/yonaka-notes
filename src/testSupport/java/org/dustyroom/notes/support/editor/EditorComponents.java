package org.dustyroom.notes.support.editor;

import java.awt.Component;
import java.awt.Container;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JMenu;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class EditorComponents {
    public static <T extends Component> T find(Container root, Class<T> type) {
        for (Component child : root.getComponents()) {
            if (type.isInstance(child)) {
                return type.cast(child);
            }
            if (child instanceof Container container) {
                T found = find(container, type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    public static AbstractButton button(Container root, String name) {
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
