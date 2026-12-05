package org.dustyroom.notes.be.models.i18n;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Value;

@Value
public class Language {
    String id;
    String name;
    Map<String, String> messages;

    public Language(String id, String name, Map<String, String> messages) {
        this.id = id;
        this.name = name;
        this.messages = Collections.unmodifiableMap(new LinkedHashMap<>(messages));
    }

    @Override
    public String toString() {
        return name;
    }
}
