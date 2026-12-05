package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class LocalSettings {
    public static void reset(Path paper, Preferences settings) throws IOException, BackingStoreException {
        Path recent = RecentNotebooks.databaseBeside(paper);
        boolean hasPaper = !Files.notExists(paper);
        boolean hasRecent = !Files.notExists(recent);
        PreferenceReset preferences = new PreferenceReset(settings);
        if (!hasPaper && !hasRecent) {
            try {
                preferences.clear();
            } catch (BackingStoreException | RuntimeException failure) {
                try {
                    preferences.restore();
                } catch (IOException | RuntimeException restoreFailure) {
                    failure.addSuppressed(restoreFailure);
                }
                throw failure;
            }
            return;
        }

        Path primary = hasPaper ? paper : recent;
        Path attachment = hasPaper && hasRecent ? recent : null;
        try {
            SqliteDatabase.resetTransaction(primary, attachment, sql -> {
                if (hasPaper) {
                    PaperRepository.clear(sql, "main");
                }
                if (hasRecent) {
                    RecentRepository.clear(sql, hasPaper ? SqliteDatabase.ATTACHED : "main");
                }
                try {
                    preferences.clear();
                } catch (BackingStoreException failure) {
                    throw new IOException(failure);
                }
            }, preferences::restore);
        } catch (SQLException failure) {
            throw new IOException(failure);
        }
    }
}
