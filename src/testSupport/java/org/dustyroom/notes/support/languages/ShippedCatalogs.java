package org.dustyroom.notes.support.languages;

import com.google.gson.JsonPrimitive;
import com.google.gson.reflect.TypeToken;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.models.i18n.Language;
import org.dustyroom.notes.support.FixtureFiles;

import static org.dustyroom.notes.support.FixtureFiles.LANGUAGES;
import static org.junit.jupiter.api.Assertions.*;

public final class ShippedCatalogs {
    private static final FixtureFiles BUNDLED = new FixtureFiles("/i18n/");
    private static final Pattern PLACEHOLDER = Pattern.compile("%(?:(\\d+)\\$)?[-#+ 0,(]*\\d*(?:\\.\\d+)?([a-zA-Z%])");
    public static final Set<String> REQUIRED = Set.of("en-US", "ru-RU", "ja-JP");
    private final Map<String, List<JsonPrimitive>> samples;

    public ShippedCatalogs() throws IOException {
        samples = LANGUAGES.json("format-arguments.json", new TypeToken<Map<String, List<JsonPrimitive>>>() {});
    }

    public static List<String> index() throws IOException {
        try (BufferedReader index = BUNDLED.reader("languages.txt")) {
            return index.lines().toList();
        }
    }

    public static Language read(String filename) throws IOException {
        try (BufferedReader catalog = BUNDLED.reader(filename)) {
            return I18n.parse(catalog);
        }
    }

    public void assertCompatible(Language language) {
        Map<String, String> english = I18n.english().messages();
        Map<String, String> messages = language.messages();
        if (REQUIRED.contains(language.id())) {
            assertEquals(english.keySet(), messages.keySet(), language.id());
        }
        messages.forEach((key, text) -> {
            String label = language.id() + " / " + key;
            String reference = english.get(key);
            assertNotNull(reference, label);
            assertEquals(signature(reference), signature(text), label);
            Object[] args = arguments(key);
            assertDoesNotThrow(() -> String.format(Locale.forLanguageTag(language.id()), text, args), label);
        });
    }

    public Object[] arguments(String key) {
        return samples.getOrDefault(key, List.of())
                      .stream()
                      .map(ShippedCatalogs::value)
                      .toArray();
    }

    private static Object value(JsonPrimitive sample) {
        if (sample.isString()) {
            return sample.getAsString();
        }
        if (sample.getAsBigDecimal().scale() > 0) {
            return sample.getAsBigDecimal();
        }
        return sample.getAsBigInteger();
    }

    private record Argument(int index, String conversion) {}

    private static Set<Argument> signature(String text) {
        Matcher matcher = PLACEHOLDER.matcher(text);
        Set<Argument> arguments = new HashSet<>();
        int next = 1;
        while (matcher.find()) {
            String conversion = matcher.group(2);
            if (conversion.equals("%") || conversion.equals("n")) {
                continue;
            }
            String explicit = matcher.group(1);
            int position = explicit == null ? next++ : Integer.parseInt(explicit);
            arguments.add(new Argument(position, conversion));
        }
        return arguments;
    }
}
