package org.dustyroom.notes.support.persistence;

import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.Getter;
import org.junit.jupiter.api.Assumptions;

public final class DestinationFiles {
    @Getter private final Path target;
    @Getter private final Path requested;

    public DestinationFiles(Path workspace, String first, String second) {
        target = workspace.resolve(first);
        requested = workspace.resolve(second);
    }

    public void prepare(String layout) throws IOException {
        Path directory = Files.createDirectories(target.getParent());
        switch (layout) {
            case "empty" -> { }
            case "directory-link" -> link(requested.getParent(), directory, true);
            case "parent-link" -> {
                Path child = Files.createDirectory(directory.resolve("child"));
                link(requested.getParent().getParent(), child, true);
                Assumptions.assumeTrue(Files.isSameFile(directory, requested.getParent()),
                        "The filesystem collapses .. before following directory links");
            }
            case "parent" -> Files.createDirectory(requested.getParent().getParent());
            case "file-link" -> link(requested, target, true);
            case "hard-link" -> link(requested, Files.createFile(target), false);
            case "insensitive", "sensitive", "existing-sensitive" -> {
                Files.createFile(directory.resolve("CaseProbe"));
                boolean insensitive = Files.exists(directory.resolve("caseprobe"));
                Assumptions.assumeTrue(insensitive == layout.equals("insensitive"), "Directory lookup is case-sensitive: " + !insensitive);
                if (layout.equals("existing-sensitive")) {
                    Files.createFile(target);
                    Files.createFile(requested);
                }
            }
            default -> throw new IllegalArgumentException(layout);
        }
    }

    private static void link(Path alias, Path existing, boolean symbolic) throws IOException {
        try {
            if (symbolic) {
                Files.createSymbolicLink(alias, existing);
            } else {
                Files.createLink(alias, existing);
            }
        } catch (UnsupportedOperationException | FileSystemException unavailable) {
            Assumptions.abort("Links unavailable in the test directory: " + unavailable.getMessage());
        }
    }
}
