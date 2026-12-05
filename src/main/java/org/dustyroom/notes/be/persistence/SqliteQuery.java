package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import org.jooq.DSLContext;
import org.jooq.exception.DataAccessException;

@FunctionalInterface
interface SqliteQuery<T> {
    T read(DSLContext sql) throws IOException;

    static <T> SqliteQuery<T> transactional(SqliteQuery<T> operation) {
        return sql -> {
            try {
                return sql.transactionResult(config -> operation.read(config.dsl()));
            } catch (DataAccessException failure) {
                // jOOQ wraps checked exceptions from the callback after rolling back.
                if (failure.getCause() instanceof IOException io) {
                    throw io;
                }
                throw failure;
            }
        };
    }
}
