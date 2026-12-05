package org.dustyroom.notes.be.i18n;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.dustyroom.notes.be.models.i18n.Language;
import org.dustyroom.notes.support.languages.CatalogChecks;
import org.dustyroom.notes.support.languages.CatalogTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.dustyroom.notes.support.languages.CatalogChecks.parseCatalog;
import static org.dustyroom.notes.support.FixtureFiles.LANGUAGES;
import static org.junit.jupiter.api.Assertions.*;

class TranslationFilesTest extends CatalogTestBase {
    @TempDir Path profile;
    private TranslationFiles files;

    @BeforeEach
    void openProfile() {
        files = new TranslationFiles(profile);
    }

    @Test
    void localSaveOverridesBundledEnglishImmediatelyAndAfterRestart() throws IOException {
        assertTrue(files.load().isEmpty());
        assertFalse(Files.exists(profile.resolve("translations")));

        I18n.install(files.save(parseCatalog("english-edit.json"), true));
        assertEquals("Start writing", I18n.text("file.new"));
        assertEquals("New Notebook", I18n.english().getMessages().get("file.new"));

        I18n.loadProfile(new TranslationFiles(profile).load(), "en");
        CatalogChecks.assertReloadedEnglish();
        files.save(parseCatalog("english-revised.json"), true);
        assertEquals(List.of(parseCatalog("english-revised.json")), files.load());
    }

    @Test
    void importsExportsAndReopensRenamedCatalogs() throws IOException {
        Path incoming = LANGUAGES.copy("incoming/en-us.json", profile.resolve("en-us.json"));
        Language imported = TranslationFiles.read(incoming);
        assertEquals("en-US", imported.getId());
        files.save(imported, false);
        assertThrows(FileAlreadyExistsException.class, () -> files.save(imported, false));

        String name = "Вася-перевод";
        Language renamed = files.save(new Language(name, name, imported.getMessages()), false);
        I18n.loadProfile(files.load(), name);
        assertEquals(renamed, I18n.language());
        assertEquals("2\n9", I18n.text("page.position", 2, 9));
        CatalogChecks.assertExport(profile, renamed);
        assertEquals(imported, TranslationFiles.read(profile.resolve("translations/en-US.json")));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"number-id", "boolean-name", "array-messages", "null-message", "numeric-message"})
    void rejectsMalformedCatalogFields(String fixture) throws IOException {
        Path incoming = LANGUAGES.copy("invalid/" + fixture + ".json", profile.resolve("import.json"));
        assertThrows(IOException.class, () -> TranslationFiles.read(incoming));
    }

    @Test
    void skipsBrokenCatalogAndPreservesValidCatalog() throws IOException {
        Language valid = files.save(I18n.english(), false);
        Path broken = LANGUAGES.copy("invalid/empty-object.json", profile.resolve("translations/broken.json"));

        assertThrows(IOException.class, () -> TranslationFiles.read(broken));
        assertEquals(List.of(valid), files.load());
    }

    @Test
    void unsafeNameCannotEscapeTheCatalogDirectory() throws IOException {
        Language valid = files.save(I18n.english(), false);
        Language unsafe = parseCatalog("unsafe-name.json");
        assertThrows(IOException.class, () -> files.save(unsafe, false));
        assertFalse(Files.exists(profile.resolve("outside.json")));
        assertEquals(List.of(valid), files.load());
    }
}
