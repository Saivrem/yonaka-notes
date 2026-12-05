package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
final class PreferenceReset {
    private final Preferences settings;
    private Map<String, String> previous;

    void clear() throws BackingStoreException {
        Map<String, String> snapshot = new HashMap<>();
        for (String key : settings.keys()) {
            snapshot.put(key, settings.get(key, ""));
        }
        previous = snapshot;
        settings.clear();
        settings.flush();
    }

    void restore() throws IOException {
        if (previous == null) {
            return;
        }
        try {
            previous.forEach(settings::put);
            settings.flush();
        } catch (BackingStoreException failure) {
            throw new IOException(failure);
        }
    }
}
