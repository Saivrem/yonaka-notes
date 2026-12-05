package org.dustyroom.notes.be.i18n;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.dustyroom.notes.be.models.i18n.Language;
import org.dustyroom.notes.support.languages.CatalogChecks;
import org.dustyroom.notes.support.languages.CatalogTestBase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.dustyroom.notes.support.languages.CatalogChecks.parseCatalog;
import static org.junit.jupiter.api.Assertions.*;

class TranslationFilesTest extends CatalogTestBase {
    @Test
    void localSaveOverridesBundledEnglishImmediatelyAndAfterRestart() throws IOException {
        assertTrue(catalogFiles().load().isEmpty());
        assertFalse(Files.exists(workspace.resolve("translations")));

        I18n.install(catalogFiles().save(parseCatalog("english-edit.json"), true));
        assertEquals("Start writing", I18n.text("file.new"));
        assertEquals("New Notebook", I18n.english().getMessages().get("file.new"));

        restartCatalogs("en");
        CatalogChecks.assertReloadedEnglish();
        catalogFiles().save(parseCatalog("english-revised.json"), true);
        assertEquals(List.of(parseCatalog("english-revised.json")), catalogFiles().load());
    }

    @Test
    void importsExportsAndReopensRenamedCatalogs() throws IOException {
        Path incoming = installCatalog("incoming/en-us.json", "en-us.json");
        Language imported = TranslationFiles.read(incoming);
        assertEquals("en-US", imported.getId());
        catalogFiles().save(imported, false);
        assertThrows(FileAlreadyExistsException.class, () -> catalogFiles().save(imported, false));

        String name = "Вася-перевод";
        Language renamed = catalogFiles().save(new Language(name, name, imported.getMessages()), false);
        I18n.loadProfile(catalogFiles().load(), name);
        assertEquals(renamed, I18n.language());
        assertEquals("2\n9", I18n.text("page.position", 2, 9));
        CatalogChecks.assertExport(workspace, renamed);
        assertEquals(imported, TranslationFiles.read(workspace.resolve("translations/en-US.json")));
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/languages/invalid/imports.csv", numLinesToSkip = 1)
    void rejectsMalformedCatalogFields(String fixture) throws IOException {
        Path incoming = installCatalog("invalid/" + fixture, "import.json");
        assertThrows(IOException.class, () -> TranslationFiles.read(incoming));
    }

    @Test
    void skipsBrokenCatalogAndPreservesValidCatalog() throws IOException {
        Language valid = catalogFiles().save(I18n.english(), false);
        Path broken = installCatalog("invalid/empty-object.json", "translations/broken.json");

        assertThrows(IOException.class, () -> TranslationFiles.read(broken));
        assertEquals(List.of(valid), catalogFiles().load());
    }

    @Test
    void unsafeNameCannotEscapeTheCatalogDirectory() throws IOException {
        Language valid = catalogFiles().save(I18n.english(), false);
        Language unsafe = parseCatalog("unsafe-name.json");
        assertThrows(IOException.class, () -> catalogFiles().save(unsafe, false));
        assertFalse(Files.exists(workspace.resolve("outside.json")));
        assertEquals(List.of(valid), catalogFiles().load());
    }
}
