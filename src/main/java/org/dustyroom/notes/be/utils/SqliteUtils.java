package org.dustyroom.notes.be.utils;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class SqliteUtils {
    public static Connection connect(Path database) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + database.toUri().toASCIIString());
    }

    public static Connection connectReadOnly(Path database) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + database.toUri().toASCIIString() + "?mode=ro");
    }

    public static Connection connectExisting(Path database) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + database.toUri().toASCIIString() + "?mode=rw");
    }

    public static DSLContext context(Connection connection) {
        return DSL.using(connection, SQLDialect.SQLITE);
    }

    public static void inTransaction(Connection connection, SqliteWork work) throws SQLException, IOException {
        inTransaction(connection, work, IoAction.NONE, IoAction.NONE);
    }

    public static void inTransaction(Connection connection, SqliteWork work, IoAction onRollback, IoAction afterCommit)
            throws SQLException, IOException {
        if (!connection.getAutoCommit()) {
            throw new SQLException("Connection already has an active transaction");
        }
        connection.setAutoCommit(false);
        try {
            work.run(context(connection));
            connection.commit();
        } catch (SQLException | IOException | RuntimeException | Error failure) {
            try {
                connection.rollback();
                connection.setAutoCommit(true);
            } catch (SQLException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
                try {
                    connection.close();
                } catch (SQLException closeFailure) {
                    failure.addSuppressed(closeFailure);
                }
            }
            runSuppressed(onRollback, failure);
            throw failure;
        }
        // The commit is durable. A cleanup error must never restore a deleted file or preferences.
        try {
            connection.setAutoCommit(true);
        } catch (SQLException cleanupFailure) {
            runSuppressed(afterCommit, cleanupFailure);
            throw cleanupFailure;
        }
        afterCommit.run();
    }

    private static void runSuppressed(IoAction action, Throwable original) {
        try {
            action.run();
        } catch (IOException | RuntimeException failure) {
            original.addSuppressed(failure);
        }
    }
}
