package org.dustyroom.notes.support.persistence;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.prefs.BackingStoreException;
import java.util.prefs.InvalidPreferencesFormatException;
import java.util.prefs.Preferences;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.support.FixtureFiles;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ProfilePreferences {
    public static void load(Preferences node, String fixture)
            throws IOException, InvalidPreferencesFormatException, BackingStoreException {
        try (InputStream input = FixtureFiles.ROOT.open(fixture)) {
            String template = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            String xml = template.formatted(node.parent().name(), node.name());
            Preferences.importPreferences(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        }
        node.flush();
    }
}
