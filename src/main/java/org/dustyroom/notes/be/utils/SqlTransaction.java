package org.dustyroom.notes.be.utils;

import java.sql.SQLException;

@FunctionalInterface
public interface SqlTransaction {
    void run() throws SQLException;
}
