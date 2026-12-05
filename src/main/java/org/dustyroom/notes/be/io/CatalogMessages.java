package org.dustyroom.notes.be.io;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import java.lang.reflect.Type;
import java.util.Map;

// Gson also accepts maps encoded as arrays of pairs. Catalogs require a JSON object.
final class CatalogMessages implements JsonDeserializer<Map<String, String>> {
    @Override
    public Map<String, String> deserialize(JsonElement json, Type type, JsonDeserializationContext context) {
        return context.deserialize(json.getAsJsonObject(), type);
    }
}
