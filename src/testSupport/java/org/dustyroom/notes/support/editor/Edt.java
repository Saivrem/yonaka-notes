package org.dustyroom.notes.support.editor;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import javax.swing.SwingUtilities;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.junit.jupiter.api.function.Executable;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class Edt {
    public static void run(Executable action) throws Exception {
        call(() -> {
            try {
                action.execute();
            } catch (Throwable failure) {
                throw propagate(failure);
            }
            return null;
        });
    }

    public static <T> T call(Callable<T> action) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) {
            return action.call();
        }
        FutureTask<T> task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        try {
            return task.get();
        } catch (ExecutionException failure) {
            throw propagate(failure.getCause());
        }
    }

    private static Exception propagate(Throwable failure) {
        if (failure instanceof Error error) {
            throw error;
        }
        return failure instanceof Exception exception ? exception : new IllegalStateException(failure);
    }
}
