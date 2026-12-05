package org.dustyroom.notes.fe;

import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import javax.swing.SwingWorker;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public final class SwingTask<T> extends SwingWorker<T, Void> {
    private final Callable<T> background;
    private final Consumer<Future<T>> finished;

    @Override
    protected T doInBackground() throws Exception {
        return background.call();
    }

    @Override
    protected void done() {
        finished.accept(this);
    }
}
