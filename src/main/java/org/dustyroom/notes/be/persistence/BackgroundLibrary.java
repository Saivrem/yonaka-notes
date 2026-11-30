package org.dustyroom.notes.be.persistence;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Properties;
import org.dustyroom.notes.be.io.StagedFile;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.FileImageInputStream;
import java.util.Iterator;
import org.dustyroom.notes.be.i18n.I18n;

public record BackgroundLibrary(Path directory) {
    private static final Set<String> EXTENSIONS = Arrays.stream(ImageIO.getReaderFileSuffixes())
            .map(suffix -> suffix.toLowerCase(Locale.ROOT))
            .collect(Collectors.toUnmodifiableSet());

    public static String name(Path path) {
        String file = path.getFileName().toString();
        int dot = file.lastIndexOf('.');
        return dot > 0 ? file.substring(0, dot) : file;
    }

    private static boolean supported(Path path) {
        String file = path.getFileName().toString();
        int dot = file.lastIndexOf('.');
        return dot > 0 && !file.startsWith(".") && EXTENSIONS.contains(file.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    public List<Path> list() throws IOException {
        if (Files.notExists(directory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(BackgroundLibrary::supported)
                    .filter(file -> Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
                    .sorted(Comparator.comparing(BackgroundLibrary::name, String.CASE_INSENSITIVE_ORDER)
                            .thenComparing(Path::toString))
                    .toList();
        }
    }

    public record Entry(Path file, String title, String description) {
        @Override
        public String toString() {
            return title;
        }
    }

    public List<Entry> entries() throws IOException {
        List<Entry> items = new ArrayList<>();
        for (Path file : list()) {
            try {
                items.add(details(file));
            } catch (IOException failure) {
                System.getLogger(BackgroundLibrary.class.getName()).log(System.Logger.Level.WARNING,
                        "Could not read background metadata for " + file, failure);
            }
        }
        items.sort(Comparator.comparing(Entry::title, String.CASE_INSENSITIVE_ORDER));
        return items;
    }

    private static Path metadata(Path file) {
        return file.resolveSibling(file.getFileName() + ".properties");
    }

    public static Entry details(Path file) throws IOException {
        Path sidecar = metadata(file);
        Properties props = new Properties();
        if (!Files.notExists(sidecar, LinkOption.NOFOLLOW_LINKS)) {
            if (!Files.isRegularFile(sidecar, LinkOption.NOFOLLOW_LINKS)) {
                throw new IOException(I18n.text("paper.invalidName"));
            }
            try (Reader reader = Files.newBufferedReader(sidecar)) {
                props.load(reader);
            } catch (IllegalArgumentException invalid) {
                throw new IOException(I18n.text("paper.invalidName"), invalid);
            }
        }
        String title = props.getProperty("title", "").strip();
        return new Entry(file, title.isEmpty() ? name(file) : title, props.getProperty("description", ""));
    }

    private static void write(Entry entry) throws IOException {
        Properties props = new Properties();
        props.setProperty("title", entry.title());
        props.setProperty("description", entry.description());
        StagedFile.write(metadata(entry.file()), writer -> props.store(writer, null),
                StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    private void checkCurrent(Entry expected) throws IOException {
        Path file = expected.file();
        if (!directory.equals(file.getParent()) || !supported(file)
                || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || !expected.equals(details(file))) {
            throw new IOException(I18n.text("paper.changed"));
        }
    }

    public void save(Entry expected, String title, String description) throws IOException {
        if (title.isBlank()) {
            throw new IOException(I18n.text("paper.blankTitle"));
        }
        locked(() -> {
            checkCurrent(expected);
            write(new Entry(expected.file(), title.strip(), description));
        });
    }

    public void remove(Entry expected) throws IOException {
        locked(() -> {
            checkCurrent(expected);
            Path file = expected.file();
            Path staged = Files.createTempFile(directory, ".remove-", ".tmp");
            try {
                Files.move(file, staged, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException failure) {
                Files.deleteIfExists(staged);
                throw failure;
            }
            try {
                Files.deleteIfExists(metadata(file));
            } catch (IOException failure) {
                Files.move(staged, file);
                throw failure;
            }
            Files.delete(staged);
        });
    }

    public static BufferedImage read(Path file) throws IOException {
        BufferedImage image = ImageIO.read(file.toFile());
        if (image == null) {
            throw new IOException(I18n.text("file.unsupported"));
        }
        return image;
    }

    public static BufferedImage preview(Path file, int maximum) throws IOException {
        try (FileImageInputStream input = new FileImageInputStream(file.toFile())) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IOException(I18n.text("file.unsupported"));
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int longest = Math.max(reader.getWidth(0), reader.getHeight(0));
                int step = Math.max(1, Math.ceilDiv(longest, maximum));
                ImageReadParam params = reader.getDefaultReadParam();
                params.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, params);
            } finally {
                reader.dispose();
            }
        }
    }

    public BufferedImage importImage(Path source) throws IOException {
        String filename = source.getFileName().toString();
        String stem = name(source);
        if (!supported(source) || stem.isBlank() || stem.endsWith(".") || stem.endsWith(" ")
                || filename.matches("(?s).*[<>:\"/\\\\|?*\\p{Cntrl}].*")
                || stem.matches("(?i)(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(\\..*)?")) {
            throw new IOException(I18n.text("paper.invalidName"));
        }
        Files.createDirectories(directory);
        Path staged = Files.createTempFile(directory, ".import-", ".tmp");
        try {
            Files.copy(source, staged, StandardCopyOption.REPLACE_EXISTING);
            BufferedImage image = read(staged);
            Entry sourceDetails = details(source);
            Path target = directory.resolve(filename);
            locked(() -> {
                checkDuplicate(stem);
                if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)
                        || Files.exists(metadata(target), LinkOption.NOFOLLOW_LINKS)) {
                    throw new IOException(I18n.text("paper.duplicate", stem));
                }
                write(new Entry(target, sourceDetails.title(), sourceDetails.description()));
                try {
                    Files.move(staged, target);
                } catch (IOException failure) {
                    Files.deleteIfExists(metadata(target));
                    throw failure;
                }
            });
            return image;
        } finally {
            Files.deleteIfExists(staged);
        }
    }

    private void checkDuplicate(String stem) throws IOException {
        String normalized = Normalizer.normalize(stem, Normalizer.Form.NFC);
        for (Path file : list()) {
            if (Normalizer.normalize(name(file), Normalizer.Form.NFC).equalsIgnoreCase(normalized)) {
                throw new IOException(I18n.text("paper.duplicate", stem));
            }
        }
    }

    @FunctionalInterface
    private interface Change {
        void run() throws IOException;
    }

    private void locked(Change change) throws IOException {
        try (FileChannel channel = FileChannel.open(directory.resolve(".import.lock"), StandardOpenOption.CREATE,
                StandardOpenOption.WRITE); FileLock lock = channel.tryLock()) {
            if (lock == null) {
                throw new IOException(I18n.text("paper.importBusy"));
            }
            change.run();
        } catch (OverlappingFileLockException busy) {
            throw new IOException(I18n.text("paper.importBusy"), busy);
        }
    }
}
