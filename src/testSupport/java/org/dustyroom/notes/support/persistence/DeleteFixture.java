package org.dustyroom.notes.support.persistence;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.be.persistence.RecentNotebook;
import org.dustyroom.notes.be.persistence.RecentNotebooks;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.dustyroom.notes.support.persistence.PersistenceTestBase.DOCUMENT;
import static org.dustyroom.notes.support.persistence.PersistenceTestBase.seed;
import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
public final class DeleteFixture {
    private final NotebookProfile profile;
    private final SettingsFixture settings;
    private List<String> originalRows;

    public RecentNotebook prepare() throws Exception {
        settings.loadWithSavedPage(4);
        RecentNotebooks recent = profile.recent();
        Path file = ROOT.copy("home/red-ink.tif", profile.getDirectory().resolve("remove.tif"));
        recent.remember(file, DOCUMENT, true);
        RecentNotebook card = recent.entries().getFirst();
        assertEquals(file, card.getPath());
        assertEquals(DOCUMENT, card.getId());
        originalRows = settings.readDatabaseRows();
        settings.assertState("delete-ready");
        return card;
    }

    public void delete(RecentNotebook card) throws IOException {
        profile.recent().delete(card, profile.papers());
    }

    public void assertDeleteRejectedByTrigger(RecentNotebook card) throws Exception {
        seed(profile.getDatabase(), "delete/reject-import.sql");
        try {
            SqliteFailures.assertTriggerRejects(() -> delete(card), "fixture rejected import deletion");
        } finally {
            seed(profile.getDatabase(), "delete/allow-import.sql");
        }
    }

    public void assertDeleteFailsAtCommit(RecentNotebook card) throws Exception {
        SqliteFailures.assertBusyAtCommit(profile.getDatabase(), () -> delete(card), () -> isStaged(card));
    }

    public IOException replaceOriginalWhileCommitIsBlocked(RecentNotebook card) throws Exception {
        return SqliteFailures.assertBusyAtCommit(profile.getDatabase(), () -> delete(card), () -> {
            if (!isStaged(card)) {
                return false;
            }
            ROOT.copy("home/blue-ink.tif", card.getPath());
            return true;
        });
    }

    public void assertBothFilesRecoverable(RecentNotebook card, IOException failure) throws Exception {
        List<Path> retained = stagedFiles();
        assertEquals(1, retained.size());
        Path original = retained.getFirst();
        assertTrue(failure.getMessage().contains(original.toString()), failure::getMessage);
        assertBytes("home/red-ink.tif", original);
        assertBytes("home/blue-ink.tif", card.getPath());
        assertEquals(originalRows, settings.readDatabaseRows());
        settings.assertState("delete-ready");
    }

    private boolean isStaged(RecentNotebook card) throws IOException {
        if (Files.exists(card.getPath())) {
            return false;
        }
        List<Path> staged = stagedFiles();
        if (staged.isEmpty()) {
            return false;
        }
        assertEquals(1, staged.size());
        assertBytes("home/red-ink.tif", staged.getFirst());
        return true;
    }

    public void assertRestored(RecentNotebook card) throws Exception {
        assertEquals(originalRows, settings.readDatabaseRows());
        settings.assertState("delete-ready");
        assertBytes("home/red-ink.tif", card.getPath());
        assertTrue(stagedFiles().isEmpty());
    }

    public void assertDeleted(RecentNotebook card) throws Exception {
        settings.assertState("delete-complete");
        assertTrue(Files.notExists(card.getPath()));
        assertTrue(stagedFiles().isEmpty());
    }

    private List<Path> stagedFiles() throws IOException {
        try (Stream<Path> files = Files.list(profile.getDirectory())) {
            return files.filter(path -> path.getFileName().toString().startsWith(".yonaka-delete-"))
                        .toList();
        }
    }

    private static void assertBytes(String fixture, Path file) throws IOException {
        try (InputStream source = ROOT.open(fixture)) {
            assertArrayEquals(source.readAllBytes(), Files.readAllBytes(file), file.toString());
        }
    }
}
