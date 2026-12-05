package org.dustyroom.notes.be.io;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import com.google.gson.reflect.TypeToken;
import org.dustyroom.notes.be.models.i18n.Language;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class TranslationJson {
    private static final TypeToken<TranslationCatalog> CATALOG = TypeToken.get(TranslationCatalog.class);

    public static Language read(Reader input) {
        TranslationCatalog catalog = JsonSerde.read(input, CATALOG);
        if (catalog == null || catalog.getId() == null || catalog.getId().isBlank()
                || catalog.getName() == null || catalog.getName().isBlank() || catalog.getMessages() == null
                || catalog.getMessages().containsValue(null)) {
            throw new IllegalArgumentException("Expected a translation with an id, name and messages");
        }
        return new Language(catalog.getId(), catalog.getName(), catalog.getMessages());
    }

    public static void write(Writer output, Language language) throws IOException {
        JsonSerde.write(output, new TranslationCatalog(language.getId(), language.getName(), language.getMessages()));
        output.write('\n');
    }
}
