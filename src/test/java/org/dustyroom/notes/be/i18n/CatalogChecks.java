package org.dustyroom.notes.be.i18n;

import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Collectors;
import org.dustyroom.notes.be.models.i18n.Language;

import static org.dustyroom.notes.support.FixtureFiles.LANGUAGES;
import static org.junit.jupiter.api.Assertions.*;

final class CatalogChecks {
    private CatalogChecks() {}

    static void assertReloadedEnglish() throws IOException {
        Map<String, String> expected = LANGUAGES.json("reload.json", new TypeToken<Map<String, String>>() {});
        Map<String, String> actual = expected.keySet()
                                             .stream()
                                             .collect(Collectors.toMap(key -> key, I18n::text));
        assertEquals(expected, actual);
        long english = I18n.languages()
                           .stream()
                           .filter(language -> language.id().equals("en-US"))
                           .count();
        assertEquals(1, english);
    }

    static void assertExport(Path profile, Language catalog) throws IOException {
        String filename = catalog.id() + ".json";
        Path exported = profile.resolve(filename);
        TranslationFiles.write(exported, catalog, false);
        assertEquals(catalog, TranslationFiles.read(exported));
        assertEquals(-1L, Files.mismatch(profile.resolve("translations").resolve(filename), exported));
    }
}
