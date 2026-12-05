package org.dustyroom.notes.support.languages;

import java.util.List;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.models.i18n.Language;
import org.dustyroom.notes.support.TestBase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.parallel.Isolated;

@Isolated("I18n keeps the active language and installed catalogs for the whole application")
public abstract class CatalogTestBase extends TestBase {
    private List<Language> installed;
    private String selected;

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
