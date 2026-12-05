package org.dustyroom.notes.be.utils;

import java.io.IOException;
import java.sql.SQLException;
import org.jooq.DSLContext;

@FunctionalInterface
public interface SqliteWork {
    void run(DSLContext sql) throws IOException, SQLException;
}
