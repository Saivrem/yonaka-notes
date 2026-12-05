package org.dustyroom.notes.support.persistence;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.utils.SqliteUtils;
import org.junit.jupiter.api.function.Executable;

import static org.dustyroom.notes.support.persistence.PersistenceTestBase.query;
import static org.junit.jupiter.api.Assertions.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class SqliteFailures {
    private static final int SQLITE_BUSY = 5;
    private static final int SQLITE_CONSTRAINT = 19;

    static void assertTriggerRejects(Executable operation, String message) {
        IOException failure = assertThrows(IOException.class, operation);
        SQLException constraint = sqliteCause(failure, SQLITE_CONSTRAINT);
        assertTrue(constraint.getMessage().contains(message), constraint::getMessage);
    }

    static IOException assertBusyAtCommit(Path database, Executable operation, Callable<Boolean> beforeCommit) throws Exception {
        try (ExecutorService writer = Executors.newSingleThreadExecutor();
             Connection reader = SqliteUtils.connectReadOnly(database)) {
            reader.setAutoCommit(false);
            try (Statement reads = reader.createStatement()) {
                try (ResultSet mode = reads.executeQuery(query("journal-mode"))) {
                    assertTrue(mode.next());
                    assertEquals("delete", mode.getString(1));
                }
                try (ResultSet snapshot = reads.executeQuery(query("hold-reader"))) {
                    assertTrue(snapshot.next());
                    assertTrue(snapshot.getInt(1) > 0);
                }
            }

            // A SHARED lock leaves the writer free to change both databases. Only its COMMIT needs EXCLUSIVE.
            Future<IOException> result = writer.submit(() -> assertThrows(IOException.class, operation));
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
            while (!beforeCommit.call()) {
                try {
                    IOException early = result.get(20, TimeUnit.MILLISECONDS);
                    fail("The writer failed before the change preceding COMMIT was observable", early);
                } catch (TimeoutException pending) {
                    assertTrue(System.nanoTime() < deadline, "The writer did not reach its pre-COMMIT change");
                }
            }
            IOException failure = result.get(15, TimeUnit.SECONDS);
            SQLException busy = sqliteCause(failure, SQLITE_BUSY);
            assertTrue(Arrays.stream(busy.getStackTrace())
                             .anyMatch(frame -> frame.getClassName().startsWith("org.sqlite.")
                                     && frame.getMethodName().equals("commit")), busy::toString);
            return failure;
        }
    }

    private static SQLException sqliteCause(IOException failure, int primaryCode) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && (sql.getErrorCode() & 0xff) == primaryCode) {
                return sql;
            }
        }
        return fail("Expected SQLite error " + primaryCode, failure);
    }
}
