package org.dustyroom.notes.be.utils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class DocumentPaths {
    /** Resolve dot segments through the filesystem, preserving the final entry for atomic replacement. */
    public static Path destination(Path path) throws IOException {
        Path file = path.toAbsolutePath();
        Path parent = file.getParent();
        if (parent == null || parent.equals(parent.normalize())) {
            return file;
        }
        try {
            return parent.toRealPath().resolve(file.getFileName());
        } catch (NoSuchFileException missing) {
            // A missing directory may be created before a retry. Keep the exact path chosen.
            return file;
        }
    }

    /** Atomic replacement changes a directory entry. Other links to its old inode survive. */
    public static boolean sameDestination(Path first, Path second) {
        return sameEntry(first, second, false);
    }

    public static boolean mayShareDestination(Path first, Path second) {
        return sameEntry(first, second, true);
    }

    /** Return the first pending publication the reader must wait for, or null if it can proceed. */
    public static Path pendingDestination(List<Path> destinations, Path requested) {
        return destinations.stream()
                           .filter(target -> readsDestination(target, requested))
                           .findFirst()
                           .orElse(null);
    }

    /** Reading follows a final symbolic link, including a link to a not-yet-published file. */
    public static boolean readsDestination(Path target, Path requested) {
        Path reader = requested.toAbsolutePath();
        Set<String> visited = new HashSet<>();
        try {
            while (true) {
                if (mayShareDestination(target, reader)) {
                    return true;
                }
                if (!Files.isSymbolicLink(reader)) {
                    break;
                }
                Path link = reader.getParent().toRealPath().resolve(reader.getFileName());
                if (!visited.add(link.toString())) {
                    break;
                }
                reader = link.resolveSibling(Files.readSymbolicLink(link));
            }
        } catch (IOException ignored) {
            // Opening the document reports an unreadable link.
        }
        return false;
    }

    private static boolean sameEntry(Path first, Path second, boolean waitWhenUnknown) {
        Path a = first.toAbsolutePath();
        Path b = second.toAbsolutePath();
        boolean unknownChild = false;
        while (true) {
            Path parent = a.getParent();
            Path otherParent = b.getParent();
            if (parent == null || otherParent == null) {
                return false;
            }

            String name = a.getFileName().toString();
            String other = b.getFileName().toString();
            if (!name.equalsIgnoreCase(other)) {
                return false;
            }
            try {
                if (!Files.isSameFile(parent, otherParent)) {
                    return false;
                }
                if (unknownChild) {
                    return waitWhenUnknown;
                }
                if (name.equals(other)) {
                    return true;
                }
                if (Files.exists(a, LinkOption.NOFOLLOW_LINKS)) {
                    return Files.exists(b, LinkOption.NOFOLLOW_LINKS) && oneSpelling(parent, name);
                }
                return ignoresCase(parent, waitWhenUnknown);
            } catch (NoSuchFileException missingParent) {
                // A new destination may have more than one missing component.
                unknownChild |= !name.equals(other);
                a = parent;
                b = otherParent;
            } catch (DirectoryIteratorException | UncheckedIOException | IOException inaccessible) {
                return waitWhenUnknown;
            }
        }
    }

    private static boolean ignoresCase(Path directory, boolean unknown) throws IOException {
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(directory)) {
            for (Path entry : entries) {
                String name = entry.getFileName().toString();
                String other = alternateCase(name);
                if (!name.equals(other)) {
                    return Files.exists(directory.resolve(other), LinkOption.NOFOLLOW_LINKS)
                            && oneSpelling(directory, name);
                }
            }
        }
        // The case rules of an empty directory can't be observed without creating a file.
        return unknown;
    }

    private static String alternateCase(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        String other = name.equals(lower) ? name.toUpperCase(Locale.ROOT) : lower;
        return name.equalsIgnoreCase(other) ? other : name;
    }

    private static boolean oneSpelling(Path directory, String name) throws IOException {
        // A case-sensitive directory may contain even two hard or symbolic links to one inode.
        try (Stream<Path> entries = Files.list(directory)) {
            return entries.map(Path::getFileName)
                          .map(Path::toString)
                          .filter(name::equalsIgnoreCase)
                          .limit(2)
                          .count() == 1;
        }
    }
}
