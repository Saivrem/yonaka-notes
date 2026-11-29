package org.dustyroom.notes.be.persistence;

import java.awt.image.BufferedImage;
import java.io.IOException;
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

    public static BufferedImage read(Path file) throws IOException {
        BufferedImage image = ImageIO.read(file.toFile());
        if (image == null) {
            throw new IOException(I18n.text("file.unsupported"));
        }
        return image;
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
            publish(staged, filename, stem);
            return image;
        } finally {
            Files.deleteIfExists(staged);
        }
    }

    private void publish(Path staged, String filename, String stem) throws IOException {
        try (FileChannel channel = FileChannel.open(directory.resolve(".import.lock"), StandardOpenOption.CREATE,
                StandardOpenOption.WRITE); FileLock lock = channel.tryLock()) {
            if (lock == null) {
                throw new IOException(I18n.text("paper.importBusy"));
            }
            String normalized = Normalizer.normalize(stem, Normalizer.Form.NFC);
            for (Path file : list()) {
                if (Normalizer.normalize(name(file), Normalizer.Form.NFC).equalsIgnoreCase(normalized)) {
                    throw new IOException(I18n.text("paper.duplicate", stem));
                }
            }
            Files.move(staged, directory.resolve(filename));
        } catch (OverlappingFileLockException busy) {
            throw new IOException(I18n.text("paper.importBusy"), busy);
        }
    }
}
