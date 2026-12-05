package org.dustyroom.notes.support;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.prefs.Preferences;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.junit.jupiter.api.io.TempDir;

public abstract class ProfileTestBase extends TestBase {
    @TempDir protected Path workspace;

    protected final NotebookProfile getProfile() {
        return resource(NotebookProfile.class, () -> createProfile(workspace));
    }

    protected final NotebookProfile newProfile(String name) throws IOException {
        return createProfile(Files.createDirectory(workspace.resolve(name)));
    }

    private NotebookProfile createProfile(Path directory) {
        Preferences parent = Preferences.userRoot();
        Preferences node = parent.node("yonaka-test-" + UUID.randomUUID());
        own(() -> {
            node.removeNode();
            parent.flush();
        });
        return new NotebookProfile(directory.resolve("settings.sqlite3"), node.node("settings"));
    }
}
