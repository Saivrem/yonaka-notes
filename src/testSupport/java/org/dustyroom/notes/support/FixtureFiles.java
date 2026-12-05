package org.dustyroom.notes.support;

import lombok.RequiredArgsConstructor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.dustyroom.notes.be.models.NotebookPaper;
import org.dustyroom.notes.support.persistence.NotebookPaperDeserializer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

@RequiredArgsConstructor
public final class FixtureFiles {
    public static final FixtureFiles ROOT = new FixtureFiles("/");
    public static final FixtureFiles LANGUAGES = new FixtureFiles("/languages/");
    public static final FixtureFiles PERSISTENCE = new FixtureFiles("/persistence/");
    private static final Gson JSON = new GsonBuilder()
            .registerTypeAdapter(NotebookPaper.class, new NotebookPaperDeserializer())
            .create();
    private final String directory;

    public InputStream open(String name) throws IOException {
        String path = directory + name;
        InputStream input = FixtureFiles.class.getResourceAsStream(path);
        if (input == null) {
            throw new IOException("Missing resource " + path);
        }
        return input;
    }

    public BufferedImage image(String name) throws IOException {
        try (InputStream input = open(name)) {
            BufferedImage image = ImageIO.read(input);
            if (image == null) {
                throw new IOException("Unreadable image " + directory + name);
            }
            return image;
        }
    }

    public void assertBytes(String name, Path actual) throws IOException {
        try (InputStream expected = open(name)) {
            assertArrayEquals(expected.readAllBytes(), Files.readAllBytes(actual), name);
        }
    }

    public BufferedReader reader(String name) throws IOException {
        return new BufferedReader(new InputStreamReader(open(name), StandardCharsets.UTF_8));
    }

    public <T> T json(String name, Class<T> type) throws IOException {
        return readJson(name, type);
    }

    public <T> List<T> jsonList(String name, Class<T> elementType) throws IOException {
        Type list = TypeToken.getParameterized(List.class, elementType).getType();
        return readJson(name, list);
    }

    public <T> Map<String, T> jsonMap(String name, Class<T> valueType) throws IOException {
        Type map = TypeToken.getParameterized(Map.class, String.class, valueType).getType();
        return readJson(name, map);
    }

    public <T> Map<String, List<T>> jsonListMap(String name, Class<T> elementType) throws IOException {
        Type list = TypeToken.getParameterized(List.class, elementType).getType();
        Type map = TypeToken.getParameterized(Map.class, String.class, list).getType();
        return readJson(name, map);
    }

    private <T> T readJson(String name, Type type) throws IOException {
        try (BufferedReader input = reader(name)) {
            return JSON.fromJson(input, type);
        }
    }

    public <T> void assertByExpected(String name, Class<T> type, T actual) throws IOException {
        assertEquals(json(name, type), actual, name);
    }

    public Path copy(String name, Path target) throws IOException {
        try (InputStream input = open(name)) {
            Files.copy(input, target);
        }
        return target;
    }
}
