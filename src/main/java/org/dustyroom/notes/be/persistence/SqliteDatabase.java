package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Consumer;
import java.util.function.Function;
import lombok.Getter;
import org.dustyroom.notes.be.utils.SqliteUtils;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.exception.DataAccessException;
import org.jooq.impl.DSL;

final class SqliteDatabase {
    @Getter
    private final Path path;
    private final SqliteSchema schema;

    SqliteDatabase(Path path, SqliteSchema schema) {
        this.path = path.toAbsolutePath();
        this.schema = schema;
    }

    Connection open() throws SQLException, IOException {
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

    Connection openReadOnly() throws SQLException {
        return SqliteUtils.connectReadOnly(path);
    }

    <T> T query(Function<DSLContext, T> operation) throws SQLException, IOException {
        try (Connection connection = open()) {
            return operation.apply(DSL.using(connection, SQLDialect.SQLITE));
        } catch (DataAccessException failure) {
            throw new SQLException(failure.getMessage(), failure);
        }
    }

    void transaction(Consumer<DSLContext> operation) throws SQLException, IOException {
        try (Connection connection = open()) {
            DSLContext sql = DSL.using(connection, SQLDialect.SQLITE);
            SqliteUtils.inTransaction(connection, () -> operation.accept(sql));
        } catch (DataAccessException failure) {
            throw new SQLException(failure.getMessage(), failure);
        }
    }
}
