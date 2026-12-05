package org.dustyroom.notes.support.editor;

import java.awt.event.ContainerAdapter;
import java.awt.event.ContainerEvent;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JMenuItem;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public final class MenuItemAdded extends ContainerAdapter {
    private final String label;
    private final CountDownLatch added = new CountDownLatch(1);

    @Override
    public void componentAdded(ContainerEvent event) {
        if (event.getChild() instanceof JMenuItem item && label.equals(item.getText())) {
            added.countDown();
        }
    }

    public boolean await() throws InterruptedException {
        return added.await(5, TimeUnit.SECONDS);
    }
}
