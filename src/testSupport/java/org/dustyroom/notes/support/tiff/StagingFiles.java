package org.dustyroom.notes.support.tiff;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import lombok.Getter;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;

public final class StagingFiles {
    @Getter private final Path target;
    private Path staged;

    public StagingFiles(Path directory) {
        target = directory.resolve("notebook.tif");
    }

    public void install(String fixture) throws IOException {
        ROOT.copy(fixture, target);
    }

    public Path stage(String fixture) throws IOException {
        staged = ROOT.copy(fixture, target.resolveSibling(Path.of(fixture).getFileName()));
        return staged;
    }

    public Path blockCleanup() throws IOException {
        Files.deleteIfExists(staged);
        Files.createDirectory(staged);
        Files.createFile(staged.resolve("busy"));
        return staged;
    }

    public void editInPlace(String fixture) throws IOException {
        Path other = stage(fixture);
        FileTime edited = FileTime.from(Files.getLastModifiedTime(target).toInstant().plusSeconds(60));
        Files.write(target, Files.readAllBytes(other));
        Files.setLastModifiedTime(target, edited);
    }

    public void assertPublished(String fixture) throws IOException {
        ROOT.assertBytes(fixture, target);
    }
}
