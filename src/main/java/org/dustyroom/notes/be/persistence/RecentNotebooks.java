package org.dustyroom.notes.be.persistence;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.Locale;
import java.util.stream.Stream;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.NotebookCover;
import org.dustyroom.notes.be.utils.SqliteUtils;

public final class RecentNotebooks {
    private final Path database;

    public RecentNotebooks(Path database) {
        this.database = database.toAbsolutePath();
    }

    public record Entry(Path path, UUID id, BufferedImage cover, TiffReader.Details details) {
        public String title() {
            if (details != null && !details.info().title().isEmpty()) {
                return details.info().title();
            }
            return path.getFileName().toString();
        }
    }

    private Connection connect() throws SQLException, IOException {
        Files.createDirectories(database.getParent());
        Connection connection = SqliteUtils.connect(database);
        try (Statement sql = connection.createStatement()) {
            sql.execute("""
                    CREATE TABLE IF NOT EXISTS recent (
                        path TEXT PRIMARY KEY, uuid TEXT NOT NULL, cover BLOB NOT NULL, opened INTEGER NOT NULL
                    )
                    """);
            return connection;
        } catch (SQLException failure) {
            connection.close();
            throw failure;
        }
    }

    public BufferedImage remember(Path path, UUID id, boolean opened) throws IOException {
        Path file = path.toAbsolutePath().normalize();
        BufferedImage cover = thumbnail(file, TiffReader.details(file));
        try (Connection connection = connect()) {
            SqliteUtils.update(connection, """
                    INSERT INTO recent(path, uuid, cover, opened) VALUES(?, ?, ?, max(?, coalesce((SELECT max(opened)+1 FROM recent), 0)))
                    ON CONFLICT(path) DO UPDATE SET uuid=excluded.uuid, cover=excluded.cover,
                        opened=CASE WHEN ? THEN excluded.opened ELSE recent.opened END
                    """, file.toString(), id.toString(), png(cover), System.currentTimeMillis(), opened);
            return cover;
        } catch (SQLException failure) {
            throw new IOException(failure);
        }
    }

    private static BufferedImage thumbnail(Path path, TiffReader.Details details) throws IOException {
        NotebookCover cover = details.info().cover();
        return cover == NotebookCover.PAGE ? TiffReader.cover(path, 160) : cover.thumbnail();
    }

    private static byte[] png(BufferedImage image) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        return bytes.toByteArray();
    }

    public List<Entry> entries(Path folder) throws IOException {
        List<Entry> recent = readEntries(folder);
        if (Files.notExists(folder)) {
            return recent;
        }
        Set<Path> known = new HashSet<>();
        recent.forEach(entry -> known.add(entry.path()));
        NotebookDraft draft = new NotebookDraft(PaperStore.localDatabase().getParent());
        List<Entry> result = new ArrayList<>(recent);
        try (Stream<Path> children = Files.list(folder)) {
            List<Path> candidates = children
                    .filter(Files::isRegularFile)
                    .sorted()
                    .toList();
            for (Path path : candidates) {
                String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                if (known.contains(path) || name.startsWith(".yonaka-") || !(name.endsWith(".tif") || name.endsWith(".tiff"))) {
                    continue;
                }
                TiffReader.Details details;
                BufferedImage cover;
                try {
                    if (draft.reserved(path)) {
                        continue;
                    }
                    details = TiffReader.details(path);
                    cover = thumbnail(path, details);
                } catch (IOException ignored) {
                    continue;
                }
                UUID id = details.info().id();
                if (id == null) {
                    id = UUID.randomUUID();
                }
                try (Connection connection = connect()) {
                    SqliteUtils.update(connection, """
                            INSERT OR IGNORE INTO recent(path, uuid, cover, opened) VALUES(?, ?, ?, 0)
                            """, path.toString(), id.toString(), png(cover));
                } catch (SQLException failure) {
                    throw new IOException(failure);
                }
                result.add(new Entry(path, id, cover, details));
            }
        }
        return List.copyOf(result);
    }

    public List<Entry> entries() throws IOException {
        return readEntries(null);
    }

    private List<Entry> readEntries(Path folder) throws IOException {
        if (!Files.exists(database)) {
            return List.of();
        }
        List<Entry> entries = new ArrayList<>();
        try (Connection connection = connect(); Statement query = connection.createStatement();
             ResultSet rows = query.executeQuery("SELECT path,uuid,cover,opened FROM recent ORDER BY opened DESC,path")) {
            while (rows.next()) {
                Path path = Path.of(rows.getString("path"));
                if (rows.getLong("opened") == 0 && !path.getParent().equals(folder)) {
                    continue;
                }
                if (!Files.isRegularFile(path) || !Files.isReadable(path)) {
                    continue;
                }
                TiffReader.Details details;
                try {
                    details = TiffReader.details(path);
                } catch (IOException failure) {
                    if (!Files.isRegularFile(path) || !Files.isReadable(path)) {
                        continue;
                    }
                    // Keep a damaged TIFF visible so opening it can report the actual error.
                    details = null;
                }
                BufferedImage cover = ImageIO.read(new ByteArrayInputStream(rows.getBytes("cover")));
                entries.add(new Entry(path, UUID.fromString(rows.getString("uuid")), cover, details));
            }
        } catch (SQLException failure) {
            throw new IOException(failure);
        }
        return List.copyOf(entries);
    }
}
