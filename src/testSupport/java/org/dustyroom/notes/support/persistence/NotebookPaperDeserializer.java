package org.dustyroom.notes.support.persistence;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;
import java.util.Map;
import org.dustyroom.notes.be.models.NotebookPaper;
import org.dustyroom.notes.be.models.Paper;

public final class NotebookPaperDeserializer implements JsonDeserializer<NotebookPaper> {
    private static final Type OVERRIDES = TypeToken.getParameterized(Map.class, Integer.class, Paper.class).getType();

    @Override
    public NotebookPaper deserialize(JsonElement json, Type type, JsonDeserializationContext context) {
        JsonObject fields = json.getAsJsonObject();
        Paper defaultPaper = context.deserialize(fields.get("defaultPaper"), Paper.class);
        Map<Integer, Paper> overrides = context.deserialize(fields.get("overrides"), OVERRIDES);
        return new NotebookPaper(defaultPaper, overrides);
    }
}
