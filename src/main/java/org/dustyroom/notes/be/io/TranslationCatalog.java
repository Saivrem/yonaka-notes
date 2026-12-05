package org.dustyroom.notes.be.io;

import com.google.gson.annotations.JsonAdapter;
import java.util.Map;
import lombok.Value;

@Value
class TranslationCatalog {
    String id;
    String name;
    @JsonAdapter(CatalogMessages.class) Map<String, String> messages;
}
