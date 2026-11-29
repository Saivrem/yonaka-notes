package org.dustyroom.notes.be.persistence;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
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

    public record Entry(Path path, UUID id, BufferedImage cover, TiffReader.Details details, boolean missing) {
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

    public List<Entry> entries() throws IOException {
        if (!Files.exists(database)) {
            return List.of();
        }
        List<Entry> entries = new ArrayList<>();
        try (Connection connection = connect(); Statement query = connection.createStatement();
             ResultSet rows = query.executeQuery("SELECT path,uuid,cover FROM recent ORDER BY opened DESC,rowid DESC")) {
            while (rows.next()) {
                Path path = Path.of(rows.getString("path"));
                boolean missing = Files.notExists(path);
                TiffReader.Details details = null;
                if (!missing) {
                    try {
                        details = TiffReader.details(path);
                    } catch (IOException ignored) {
                        // Keep unreadable entries visible. Opening reports the actual error.
                    }
                }
                BufferedImage cover = ImageIO.read(new ByteArrayInputStream(rows.getBytes("cover")));
                entries.add(new Entry(path, UUID.fromString(rows.getString("uuid")), cover, details, missing));
            }
        } catch (SQLException failure) {
            throw new IOException(failure);
        }
        return List.copyOf(entries);
    }

    public void locate(Entry entry, Path replacement) throws IOException {
        Path path = replacement.toAbsolutePath().normalize();
        TiffReader.Details details = TiffReader.details(path);
        UUID found = details.info().id();
        if (!Files.notExists(entry.path()) || (found != null && !found.equals(entry.id()))) {
            throw new IOException("The selected file does not match the missing notebook");
        }
        byte[] cover = png(thumbnail(path, details));
        try (Connection connection = connect()) {
            SqliteUtils.inTransaction(connection, () -> {
                SqliteUtils.update(connection, """
                        INSERT INTO recent(path,uuid,cover,opened)
                        SELECT ?,uuid,?,opened FROM recent WHERE path=? AND uuid=?
                        ON CONFLICT(path) DO UPDATE SET cover=excluded.cover, uuid=excluded.uuid,
                            opened=max(recent.opened,excluded.opened)
                        """, path.toString(), cover, entry.path().toString(), entry.id().toString());
                SqliteUtils.update(connection, "DELETE FROM recent WHERE path=? AND uuid=?",
                        entry.path().toString(), entry.id().toString());
            });
        } catch (SQLException failure) {
            throw new IOException(failure);
        }
    }
}
