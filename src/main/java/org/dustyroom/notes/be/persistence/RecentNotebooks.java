package org.dustyroom.notes.be.persistence;

import lombok.AccessLevel;
import lombok.Getter;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.TiffDetails;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.NotebookCover;
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.utils.DocumentPaths;

public final class RecentNotebooks {
    // Positive timestamps mark opened notebooks, zero marks folder discoveries.
    private static final int HIDDEN = -1;
    private static final int COVER_BATCH = 32;
    private final SqliteDatabase database;
    @Getter(value = AccessLevel.PRIVATE, lazy = true)
    private final RecentRepository repository = new RecentRepository(database);

    public RecentNotebooks(Path database) {
        this.database = new SqliteDatabase(database, SqliteSchema.HOME);
    }

    public static RecentNotebooks local() {
        return new RecentNotebooks(databaseBeside(PaperStore.localDatabase()));
    }

    static Path databaseBeside(Path paper) {
        return paper.resolveSibling("home.sqlite3");
    }

    public int savedPage(UUID id) throws IOException {
        if (Files.notExists(database.getPath())) {
            return 0;
        }
        try {
            return getRepository().savedPage(id);
        } catch (SQLException failure) {
            throw new IOException(failure);
        }
    }

    public void savePage(UUID id, int index) throws IOException {
        try {
            getRepository().savePage(id, index);
        } catch (SQLException failure) {
            throw new IOException(failure);
        }
    }

    public BufferedImage remember(Path path, UUID id, boolean opened) throws IOException {
        Path file = DocumentPaths.destination(path);
        BufferedImage cover = thumbnail(file, TiffReader.details(file));
        try {
            getRepository().remember(file, id, png(cover), opened, aliases(file, id));
            return cover;
        } catch (SQLException failure) {
            throw new IOException(failure);
        }
    }

    public Map<String, RecentNotebook> rememberDetails(RecentNotebook entry, NotebookInfo info,
                                                      List<RecentNotebook> visible) throws IOException {
        Path path = entry.getPath();
        BufferedImage cover = remember(path, info.getId(), false);
        TiffDetails details = new TiffDetails(info, entry.getDetails().getPages());
        Map<String, RecentNotebook> changed = new HashMap<>();
        changed.put(path.toString(), RecentNotebook.read(path, info.getId(), cover, details));

        // A TIFF without XMP can have a different provisional index ID for each name.
        UUID previous = entry.getDetails().getInfo().getId();
        Path target = path.toRealPath();
        for (RecentNotebook item : visible) {
            Path other = item.getPath();
            if (item.getDetails() == null || !Objects.equals(previous, item.getDetails().getInfo().getId())
                    || !isAlias(path, target, other)) {
                continue;
            }
            try {
                changed.put(other.toString(), RecentNotebook.read(other, item.getId(), cover, details));
            } catch (IOException ignored) {
                // A link may have disappeared while the inspector was open.
            }
        }
        return changed;
    }

    private List<String> aliases(Path file, UUID id) throws SQLException, IOException {
        if (Files.notExists(database.getPath())) {
            return List.of();
        }
        // Copies can share a UUID. Only update names that still read this file after replacement.
        List<Path> copies = database.query(sql -> getRepository().copies(sql, id));
        List<String> aliases = new ArrayList<>();
        Path target = file.toRealPath();
        for (Path candidate : copies) {
            if (isAlias(file, target, candidate)) {
                aliases.add(candidate.toString());
            }
        }
        return aliases;
    }

    private static boolean isAlias(Path file, Path target, Path candidate) {
        if (candidate.toString().equals(file.toString())) {
            return false;
        }
        try {
            return DocumentPaths.sameDestination(target, candidate.toRealPath());
        } catch (IOException ignored) {
            // An offline or missing copy must keep its own cover.
            return false;
        }
    }

    public void hide(RecentNotebook entry) throws IOException {
        try {
            getRepository().hide(entry, HIDDEN);
        } catch (SQLException failure) {
            throw new IOException(failure);
        }
    }

    public void delete(RecentNotebook entry, PaperStore papers) throws IOException {
        SqliteDatabase settings = papers.exists() ? papers.getDatabase() : null;
        StagedNotebook file = new StagedNotebook(entry);
        try {
            database.transaction(settings, sql -> {
                if (!getRepository().remove(sql, entry)) {
                    throw new IOException(I18n.text("home.changed"));
                }
                UUID id = entry.getId();
                boolean shared = getRepository().copies(sql, id)
                        .stream()
                        .anyMatch(Files::isRegularFile);
                if (!shared) {
                    getRepository().forgetPosition(sql, id);
                    if (settings != null) {
                        papers.forgetAttached(sql, id);
                    }
                }
                file.stage();
            }, file::restore, file::discard);
        } catch (IOException | SQLException failure) {
            Path retained = file.getStaged();
            if (retained != null && Files.exists(retained, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException(I18n.text("home.retainedTiff", retained, failure.getMessage()), failure);
            }
            if (failure instanceof IOException io) {
                throw io;
            }
            throw new IOException(failure);
        }
    }

    private static BufferedImage thumbnail(Path path, TiffDetails details) throws IOException {
        NotebookCover cover = details.getInfo().getCover();
        return cover == NotebookCover.PAGE ? TiffReader.cover(path, 160) : cover.thumbnail();
    }

    private static byte[] png(BufferedImage image) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        return bytes.toByteArray();
    }

    public List<RecentNotebook> entries(Path folder) throws IOException {
        Map<String, List<Path>> known = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        List<RecentNotebook> recent = readEntries(folder, known);
        if (Files.notExists(folder)) {
            return recent;
        }
        recent.forEach(entry -> indexPath(known, entry.getPath()));
        NotebookDraft draft = new NotebookDraft(database.getPath().getParent());
        List<RecentNotebook> result = new ArrayList<>(recent);
        try (Stream<Path> children = Files.list(folder)) {
            List<Path> candidates = children
                    .filter(Files::isRegularFile)
                    .sorted()
                    .toList();
            for (Path path : candidates) {
                String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                if (name.startsWith(".yonaka-") || !(name.endsWith(".tif") || name.endsWith(".tiff")) || indexed(known, path)) {
                    continue;
                }
                FileStamp stamp;
                TiffDetails details;
                BufferedImage cover;
                try {
                    if (draft.reserved(path)) {
                        continue;
                    }
                    stamp = FileStamp.read(path);
                    details = TiffReader.details(path);
                    cover = thumbnail(path, details);
                    if (!stamp.equals(FileStamp.read(path))) {
                        continue;
                    }
                } catch (IOException ignored) {
                    continue;
                }
                UUID id = details.getInfo().getId();
                if (id == null) {
                    id = UUID.randomUUID();
                }
                if (getRepository().discover(path, id, png(cover))) {
                    result.add(new RecentNotebook(path, id, cover, details, stamp));
                } else {
                    // A concurrent scan, open or hide won the insert. Read the actual index row.
                    addIndexed(result, getRepository().find(path), folder, known);
                }
            }
        } catch (SQLException failure) {
            throw new IOException(failure);
        }
        return List.copyOf(result);
    }

    private static void indexPath(Map<String, List<Path>> known, Path path) {
        known.computeIfAbsent(path.toString(), ignored -> new ArrayList<>()).add(path);
    }

    private static boolean indexed(Map<String, List<Path>> known, Path path) {
        // Case folding finds candidates only. A Windows directory can hold both Book.tif and book.tif.
        String name = path.toString();
        for (Path candidate : known.getOrDefault(name, List.of())) {
            if (name.equals(candidate.toString()) || DocumentPaths.sameDestination(candidate, path)) {
                return true;
            }
        }
        return false;
    }

    public List<RecentNotebook> entries() throws IOException {
        return readEntries(null, new TreeMap<>(String.CASE_INSENSITIVE_ORDER));
    }

    private List<RecentNotebook> readEntries(Path folder, Map<String, List<Path>> hidden) throws IOException {
        if (!Files.exists(database.getPath())) {
            return List.of();
        }
        List<RecentNotebook> entries = new ArrayList<>();
        try {
            // Snapshot the SQLite order, then release its read lock before processing TIFFs.
            List<String> order = getRepository().orderedPaths(folder != null);
            for (int start = 0; start < order.size(); start += COVER_BATCH) {
                List<String> paths = order.subList(start, Math.min(start + COVER_BATCH, order.size()));
                Map<String, IndexedNotebook> rows = getRepository().entries(paths);
                for (String path : paths) {
                    addIndexed(entries, rows.get(path), folder, hidden);
                }
            }
        } catch (SQLException failure) {
            throw new IOException(failure);
        }
        return List.copyOf(entries);
    }

    private void addIndexed(List<RecentNotebook> entries, IndexedNotebook row, Path folder, Map<String, List<Path>> hidden)
            throws SQLException, IOException {
        while (row != null) {
            Path path = row.getPath();
            if (row.getOpened() <= 0 && !Objects.equals(path.getParent(), folder)) {
                return;
            }
            if (!Files.isRegularFile(path) || !Files.isReadable(path)) {
                return;
            }
            try {
                FileStamp stamp = FileStamp.read(path);
                TiffDetails details = indexedDetails(path);
                if (details == null && (!Files.isRegularFile(path) || !Files.isReadable(path))) {
                    return;
                }
                UUID indexedId = UUID.fromString(row.getId());
                UUID fileId = details == null ? null : details.getInfo().getId();
                BufferedImage cover;
                if (fileId != null && !fileId.equals(indexedId)) {
                    cover = thumbnail(path, details);
                    if (!stamp.equals(FileStamp.read(path))
                            || !getRepository().replace(row, fileId, png(cover))) {
                        row = getRepository().find(path);
                        continue;
                    }
                    indexedId = fileId;
                } else if (row.getOpened() == HIDDEN) {
                    indexPath(hidden, path);
                    return;
                } else {
                    cover = ImageIO.read(new ByteArrayInputStream(row.getCover()));
                }
                entries.add(new RecentNotebook(path, indexedId, cover, details, stamp));
                return;
            } catch (NoSuchFileException removed) {
                return;
            }
        }
    }

    private static TiffDetails indexedDetails(Path path) {
        try {
            return TiffReader.details(path);
        } catch (IOException damaged) {
            // Keep readable but damaged TIFFs visible so opening them reports the original error.
            return null;
        }
    }
}
