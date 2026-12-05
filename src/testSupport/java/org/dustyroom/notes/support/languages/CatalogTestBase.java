package org.dustyroom.notes.support.languages;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.models.i18n.Language;
import org.dustyroom.notes.be.i18n.TranslationFiles;
import org.dustyroom.notes.support.FixtureFiles;
import org.dustyroom.notes.support.ProfileTestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.parallel.Isolated;

@Isolated("I18n keeps the active language and installed catalogs for the whole application")
public abstract class CatalogTestBase extends ProfileTestBase {
    private List<Language> installed;
    private String selected;

    protected final TranslationFiles catalogFiles() {
        return resource(TranslationFiles.class, () -> new TranslationFiles(workspace));
    }

    protected final Path installCatalog(String fixture, String name) throws IOException {
        return FixtureFiles.LANGUAGES.copy(fixture, workspace.resolve(name));
    }

    protected final void restartCatalogs(String name) {
        I18n.loadProfile(new TranslationFiles(workspace).load(), name);
    }

    @BeforeEach
    final void startWithBundledCatalogs() {
        installed = I18n.languages();
        selected = I18n.language().getId();
        I18n.loadProfile(List.of(), "en-US");
    }

    @AfterEach
    final void restoreCatalogs() {
        I18n.loadProfile(installed, selected);
    }
}
