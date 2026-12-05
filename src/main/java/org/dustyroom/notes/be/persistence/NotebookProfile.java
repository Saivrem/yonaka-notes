package org.dustyroom.notes.be.persistence;

import java.nio.file.Path;
import java.util.prefs.Preferences;

public record NotebookProfile(Path database, Preferences preferences) {
    public NotebookProfile {
        database = database.toAbsolutePath();
    }

    public Path directory() {
        return database.getParent();
    }

    public PaperStore papers() {
        return new PaperStore(database);
    }

    public RecentNotebooks recent() {
        return new RecentNotebooks(RecentNotebooks.databaseBeside(database));
    }
}
