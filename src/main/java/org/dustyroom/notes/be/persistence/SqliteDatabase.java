package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import lombok.Getter;
import org.dustyroom.notes.be.utils.IoAction;
import org.dustyroom.notes.be.utils.SqliteUtils;
import org.dustyroom.notes.be.utils.SqliteWork;
import org.jooq.exception.DataAccessException;

final class SqliteDatabase {
    static final String ATTACHED = "attached";
    @Getter
    private final Path path;
    private final SqliteSchema schema;

    SqliteDatabase(Path path, SqliteSchema schema) {
        this.path = path.toAbsolutePath();
        this.schema = schema;
    }

    private Connection open() throws SQLException, IOException {
        Files.createDirectories(path.getParent());
        Connection connection = SqliteUtils.connect(path);
        try {
            schema.migrate(connection);
            return connection;
        } catch (SQLException | IOException | RuntimeException | Error failure) {
            try {
                connection.close();
            } catch (SQLException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    <T> T readOnly(SqliteQuery<T> operation) throws SQLException, IOException {
        try (Connection connection = SqliteUtils.connectReadOnly(path)) {
            return operation.read(SqliteUtils.context(connection));
        } catch (DataAccessException failure) {
            throw new SQLException(failure.getMessage(), failure);
        }
    }

    <T> T query(SqliteQuery<T> operation) throws SQLException, IOException {
        try (Connection connection = open()) {
            return operation.read(SqliteUtils.context(connection));
        } catch (DataAccessException failure) {
            throw new SQLException(failure.getMessage(), failure);
        }
    }

    void transaction(SqliteWork work) throws SQLException, IOException {
        try (Connection connection = open()) {
            SqliteUtils.inTransaction(connection, work);
        } catch (DataAccessException failure) {
            throw new SQLException(failure.getMessage(), failure);
        }
    }

    void transaction(SqliteDatabase attachment, SqliteWork work, IoAction onRollback, IoAction afterCommit)
            throws SQLException, IOException {
        try (Connection primary = open()) {
            if (attachment != null) {
                try (Connection initialized = attachment.open()) {
                    attach(primary, attachment.path);
                }
            }
            SqliteUtils.inTransaction(primary, work, onRollback, afterCommit);
        } catch (DataAccessException failure) {
            throw new SQLException(failure.getMessage(), failure);
        }
    }

    // Reset also supports partial historical schemas. Open only the files already on disk.
    static void resetTransaction(Path primary, Path attachment, SqliteWork work, IoAction onRollback)
            throws SQLException, IOException {
        try (Connection connection = SqliteUtils.connectExisting(primary)) {
            if (attachment != null) {
                attach(connection, attachment);
            }
            SqliteUtils.inTransaction(connection, work, onRollback, IoAction.NONE);
        } catch (DataAccessException failure) {
            throw new SQLException(failure.getMessage(), failure);
        }
    }

    private static void attach(Connection connection, Path path) throws IOException {
        SqliteUtils.context(connection).execute(SqliteSchema.script("/db/sqlite/attach.sql"),
                path.toUri().toASCIIString() + "?mode=rw");
    }
}
