package org.dustyroom.notes.be.persistence;

import java.nio.file.Path;
import java.util.prefs.Preferences;
import lombok.Value;

@Value
public class NotebookProfile {
    Path database;
    Preferences preferences;

    public NotebookProfile(Path database, Preferences preferences) {
        this.database = database.toAbsolutePath();
        this.preferences = preferences;
    }

    public Path getDirectory() {
        return database.getParent();
    }

    public PaperStore papers() {
        return new PaperStore(database);
    }

    public RecentNotebooks recent() {
        return new RecentNotebooks(RecentNotebooks.databaseBeside(database));
    }
}
