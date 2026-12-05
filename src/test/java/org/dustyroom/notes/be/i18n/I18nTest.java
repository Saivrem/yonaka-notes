package org.dustyroom.notes.be.i18n;

import java.io.IOException;
import java.util.List;
import org.dustyroom.notes.be.models.i18n.Language;
import org.dustyroom.notes.support.languages.CatalogTestBase;
import org.dustyroom.notes.support.languages.ShippedCatalogs;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.MethodSource;

import static org.dustyroom.notes.support.languages.CatalogChecks.parseCatalog;
import static org.junit.jupiter.api.Assertions.*;

class I18nTest extends CatalogTestBase {
    static List<String> shippedLanguages() throws IOException {
        return ShippedCatalogs.index();
    }

    @Test
    void includesRequiredTranslations() {
        List<String> installed = I18n.languages()
                                     .stream()
                                     .map(Language::getId)
                                     .toList();
        assertTrue(installed.containsAll(ShippedCatalogs.REQUIRED), installed::toString);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("shippedLanguages")
    void shippedLanguagesHaveCompleteCompatibleMessages(String filename) throws IOException {
        Language bundled = ShippedCatalogs.read(filename);
        I18n.select(bundled.getId());
        assertEquals(bundled, I18n.language(), filename);
        new ShippedCatalogs().assertCompatible(I18n.language());
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/languages/partial-format.csv", numLinesToSkip = 1)
    void partialTranslationsFallBackAndCanReorderArguments(String key, String expected) throws IOException {
        Language partial = parseCatalog("partial.json");
        Object[] arguments = new ShippedCatalogs().arguments(key);
        assertEquals(expected, I18n.format(partial, key, arguments));
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvFileSource(resources = "/languages/selection.csv", numLinesToSkip = 1)
    void resolvesStoredLanguage(String stored, String expected) {
        I18n.select(stored);
        assertEquals(expected, I18n.language().getId());
    }

    @Test
    void unknownLanguageUsesEnglishMessages() {
        I18n.select("ru-RU");
        I18n.select("missing");
        assertEquals("New Notebook", I18n.text("file.new"));
    }

    @Test
    void parserRejectsNonStringMessages() {
        assertThrows(IllegalArgumentException.class, () -> parseCatalog("invalid/numeric-message.json"));
    }
}
