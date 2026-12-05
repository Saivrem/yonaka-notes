package org.dustyroom.notes.fe;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import com.formdev.flatlaf.util.SystemInfo;
import java.io.IOException;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.prefs.Preferences;
import javax.swing.filechooser.FileSystemView;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class NotebookFolder {
    static Path selected(Preferences settings) {
        String path = settings.get("notebookFolder", "");
        return path.isEmpty() ? defaultFolder() : Path.of(path);
    }

    static Path defaultFolder() {
        Path home = Path.of(System.getProperty("user.home"));
        Path documents = home.resolve("Documents");
        if (SystemInfo.isWindows) {
            File directory = FileSystemView.getFileSystemView().getDefaultDirectory();
            if (directory != null) {
                documents = directory.toPath();
            }
        } else if (SystemInfo.isLinux) {
            String config = System.getenv("XDG_CONFIG_HOME");
            Path directory = config == null || config.isBlank() || !Path.of(config).isAbsolute()
                    ? home.resolve(".config") : Path.of(config);
            documents = linuxDocuments(home, directory.resolve("user-dirs.dirs"));
        }
        return documents.resolve("Yonaka-notebooks");
    }

    static Path linuxDocuments(Path home, Path config) {
        try {
            for (String line : Files.readAllLines(config)) {
                String value = line.strip();
                if (value.startsWith("XDG_DOCUMENTS_DIR=\"") && value.endsWith("\"")) {
                    value = value.substring("XDG_DOCUMENTS_DIR=\"".length(), value.length() - 1);
                    if (value.equals("$HOME")) {
                        return home;
                    }
                    if (value.startsWith("$HOME/")) {
                        return home.resolve(value.substring(6));
                    }
                    Path path = Path.of(value);
                    if (path.isAbsolute()) {
                        return path;
                    }
                }
            }
        } catch (IOException | IllegalArgumentException ignored) {
            // Desktops without a user-dirs file use the conventional Documents directory.
        }
        return home.resolve("Documents");
    }
}
