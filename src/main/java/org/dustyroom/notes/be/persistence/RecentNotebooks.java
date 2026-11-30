package org.dustyroom.notes.be.persistence;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.LinkOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.Objects;
import org.dustyroom.notes.be.i18n.I18n;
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
    // Positive timestamps mark opened notebooks, zero marks folder discoveries.
    private static final int HIDDEN = -1;
    private final Path database;

    public RecentNotebooks(Path database) {
        this.database = database.toAbsolutePath();
    }

    public static RecentNotebooks local() {
        return new RecentNotebooks(databaseBeside(PaperStore.localDatabase()));
    }

    static Path databaseBeside(Path paper) {
        return paper.resolveSibling("home.sqlite3");
    }

    public record FileStamp(Object key, FileTime modified, long size) {
        static FileStamp read(Path path) throws IOException {
            BasicFileAttributes attributes = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            return new FileStamp(attributes.fileKey(), attributes.lastModifiedTime(), attributes.size());
        }
    }

    public record Entry(Path path, UUID id, BufferedImage cover, TiffReader.Details details, FileStamp stamp) {
        public static Entry read(Path path, UUID id, BufferedImage cover, TiffReader.Details details) throws IOException {
            return new Entry(path, id, cover, details, FileStamp.read(path));
        }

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
            sql.execute("""
                    CREATE TABLE IF NOT EXISTS notebook_position (
                        uuid TEXT PRIMARY KEY NOT NULL, page_index INTEGER NOT NULL CHECK (page_index >= 0)
                    )
                    """);
            return connection;
        } catch (SQLException failure) {
            connection.close();
            throw failure;
        }
    }

    public int savedPage(UUID id) throws IOException {
        if (Files.notExists(database)) {
            return 0;
        }
        try (Connection connection = connect();
             PreparedStatement query = SqliteUtils.prepare(connection,
                     "SELECT page_index FROM notebook_position WHERE uuid=?", id.toString());
             ResultSet row = query.executeQuery()) {
            return row.next() ? row.getInt(1) : 0;
        } catch (SQLException failure) {
            throw new IOException(failure);
        }
    }

    public void savePage(UUID id, int index) throws IOException {
        try (Connection connection = connect()) {
            SqliteUtils.update(connection, """
                    INSERT INTO notebook_position(uuid, page_index) VALUES(?, ?)
                    ON CONFLICT(uuid) DO UPDATE SET page_index=excluded.page_index
                    """, id.toString(), index);
        } catch (SQLException failure) {
            throw new IOException(failure);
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

    public void hide(Entry entry) throws IOException {
        try (Connection connection = connect()) {
            SqliteUtils.update(connection, "UPDATE recent SET opened=? WHERE path=? AND uuid=?",
                    HIDDEN, entry.path().toString(), entry.id().toString());
        } catch (SQLException failure) {
            throw new IOException(failure);
        }
    }

    public void delete(Entry entry, PaperStore papers) throws IOException {
        Path path = entry.path();
        try (Connection connection = connect()) {
            boolean hasPaper = papers.exists();
            if (hasPaper) {
                papers.attach(connection);
            }
            connection.setAutoCommit(false);
            String id = entry.id().toString();
            try (PreparedStatement remove = SqliteUtils.prepare(connection,
                    "DELETE FROM recent WHERE path=? AND uuid=?", path.toString(), id)) {
                if (remove.executeUpdate() != 1 || !Objects.equals(entry.stamp(), FileStamp.read(path))
                        || !Files.isRegularFile(path)) {
                    throw new IOException(I18n.text("home.changed"));
                }
            }
            try (PreparedStatement query = SqliteUtils.prepare(connection,
                    "SELECT path FROM recent WHERE uuid=?", id);
                 ResultSet copies = query.executeQuery()) {
                boolean shared = false;
                while (copies.next() && !shared) {
                    shared = Files.isRegularFile(Path.of(copies.getString(1)));
                }
                if (!shared) {
                    SqliteUtils.update(connection, "DELETE FROM notebook_position WHERE uuid=?", id);
                    if (hasPaper) {
                        papers.forgetAttached(connection, id);
                    }
                }
            }
            // Keep the file recoverable until both database changes have committed.
            Path staged = path.resolveSibling(".yonaka-delete-" + UUID.randomUUID());
            Files.move(path, staged);
            try {
                connection.commit();
            } catch (SQLException failure) {
                Files.move(staged, path);
                throw failure;
            }
            Files.delete(staged);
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
        Set<Path> known = new HashSet<>();
        List<Entry> recent = readEntries(folder, known);
        if (Files.notExists(folder)) {
            return recent;
        }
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
                result.add(Entry.read(path, id, cover, details));
            }
        }
        return List.copyOf(result);
    }

    public List<Entry> entries() throws IOException {
        return readEntries(null, new HashSet<>());
    }

    private List<Entry> readEntries(Path folder, Set<Path> hidden) throws IOException {
        if (!Files.exists(database)) {
            return List.of();
        }
        List<Entry> entries = new ArrayList<>();
        try (Connection connection = connect(); Statement query = connection.createStatement();
             ResultSet rows = query.executeQuery("SELECT path,uuid,cover,opened FROM recent ORDER BY opened DESC,path")) {
            while (rows.next()) {
                Path path = Path.of(rows.getString("path"));
                long opened = rows.getLong("opened");
                if (opened <= 0 && !path.getParent().equals(folder)) {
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
                UUID indexedId = UUID.fromString(rows.getString("uuid"));
                UUID fileId = details == null ? null : details.info().id();
                BufferedImage cover;
                if (fileId != null && !fileId.equals(indexedId)) {
                    cover = thumbnail(path, details);
                    SqliteUtils.update(connection, "UPDATE recent SET uuid=?,cover=?,opened=max(opened,0) WHERE path=?",
                            fileId.toString(), png(cover), path.toString());
                    indexedId = fileId;
                } else if (opened == HIDDEN) {
                    hidden.add(path);
                    continue;
                } else {
                    cover = ImageIO.read(new ByteArrayInputStream(rows.getBytes("cover")));
                }
                entries.add(Entry.read(path, indexedId, cover, details));
            }
        } catch (SQLException failure) {
            throw new IOException(failure);
        }
        return List.copyOf(entries);
    }
}
