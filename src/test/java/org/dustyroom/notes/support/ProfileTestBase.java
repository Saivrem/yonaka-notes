package org.dustyroom.notes.support;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

public abstract class ProfileTestBase {
    @TempDir private Path profiles;
    private Preferences nodes;
    protected NotebookProfile profile;

    @BeforeEach
    final void createProfile() throws IOException {
        nodes = Preferences.userRoot().node("yonaka-test-" + UUID.randomUUID());
        profile = newProfile("primary");
    }

    protected final NotebookProfile newProfile(String name) throws IOException {
        Path directory = Files.createDirectory(profiles.resolve(name));
        return new NotebookProfile(directory.resolve("settings.sqlite3"), nodes.node(name));
    }

    @AfterEach
    final void removePreferences() throws BackingStoreException {
        if (nodes != null) {
            Preferences parent = nodes.parent();
            nodes.removeNode();
            parent.flush();
        }
    }
}
