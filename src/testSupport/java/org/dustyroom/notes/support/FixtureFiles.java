package org.dustyroom.notes.support;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

public final class FixtureFiles {
    public static final FixtureFiles ROOT = new FixtureFiles("/");
    public static final FixtureFiles LANGUAGES = new FixtureFiles("/languages/");
    public static final FixtureFiles PERSISTENCE = new FixtureFiles("/persistence/");
    private static final Gson JSON = new Gson();
    private final String directory;

    public FixtureFiles(String directory) {
        this.directory = directory;
    }

    public InputStream open(String name) throws IOException {
        String path = directory + name;
        InputStream input = FixtureFiles.class.getResourceAsStream(path);
        if (input == null) {
            throw new IOException("Missing resource " + path);
        }
        return input;
    }

    public BufferedReader reader(String name) throws IOException {
        return new BufferedReader(new InputStreamReader(open(name), StandardCharsets.UTF_8));
    }

    public <T> T json(String name, Class<T> type) throws IOException {
        return json(name, TypeToken.get(type));
    }

    public <T> T json(String name, TypeToken<T> type) throws IOException {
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
