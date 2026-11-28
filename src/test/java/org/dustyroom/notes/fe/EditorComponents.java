package org.dustyroom.notes.fe;

import java.awt.Component;
import java.awt.Container;

final class EditorComponents {
    private EditorComponents() {
    }

    static <T extends Component> T find(Container root, Class<T> type) {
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
}
