package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.nio.file.Path;
import org.dustyroom.notes.support.persistence.DeleteFixture;
import org.dustyroom.notes.support.persistence.PersistenceTestBase;
import org.dustyroom.notes.support.persistence.RecentFixture;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RecentNotebooksTest extends PersistenceTestBase {
    @Test
    void deleteRollsBackBothDatabasesWhenImportCleanupFails() throws Exception {
        DeleteFixture deletion = getDeleteFixture();
        RecentNotebook card = deletion.prepare();

        deletion.assertDeleteRejectedByTrigger(card);
        deletion.assertRestored(card);
        deletion.delete(card);
        deletion.assertDeleted(card);
    }

    @Test
    void failedCommitRestoresTheStagedTiffAndAllowsTheSameCardToRetry() throws Exception {
        DeleteFixture deletion = getDeleteFixture();
        RecentNotebook card = deletion.prepare();
        DeleteFixture independent = newDeleteFixture("other");
        RecentNotebook otherCard = independent.prepare();

        deletion.assertDeleteFailsAtCommit(card);
        deletion.assertRestored(card);
        deletion.delete(card);
        deletion.assertDeleted(card);
        independent.assertRestored(otherCard);
    }

    @Test
    void reportsTheRetainedTiffWhenAnotherFileOccupiesTheOriginalPathDuringRollback() throws Exception {
        DeleteFixture deletion = getDeleteFixture();
        RecentNotebook card = deletion.prepare();

        IOException failure = deletion.replaceOriginalWhileCommitIsBlocked(card);
        deletion.assertBothFilesRecoverable(card, failure);
    }

    @Test
    void readingTheInitialPageLeavesAnUnusedProfileWithoutAHomeDatabase() throws Exception {
        RecentFixture history = getRecentFixture();
        history.assertDatabaseMissing();
        assertEquals(0, getProfile().recent().savedPage(DOCUMENT));
        history.assertDatabaseMissing();
    }

    @Test
    void firstRefreshRecordsTheCurrentOpenTime() throws Exception {
        RecentFixture history = getRecentFixture();
        Path file = history.install("red-ink.tif");
        long earliest = System.currentTimeMillis();

        getProfile().recent().remember(file, DOCUMENT, false);
        history.assertOpenedSince(file, earliest);
    }

    @Test
    void folderScansKeepDistinctCaseVariantsWithoutDuplicatingASingleFile() throws Exception {
        RecentFixture history = getRecentFixture();
        RecentNotebooks recent = getProfile().recent();
        Path opened = history.installCaseVariants();
        recent.remember(opened, DOCUMENT, true);

        history.assertCaseVariants(recent.entries(workspace));
        history.assertCaseVariants(recent.entries(workspace));
    }

    @Test
    void refreshingKeepsTheOpenTimeAndReopeningAdvancesPastTheNewestStoredTime() throws Exception {
        RecentFixture history = getRecentFixture();
        RecentNotebooks recent = getProfile().recent();
        Path first = history.install("red-ink.tif");
        Path second = history.install("blue-ink.tif");
        recent.remember(first, DOCUMENT, true);
        history.moveNewestOpenTimeIntoFuture();

        recent.remember(second, COPY, true);
        recent.remember(first, DOCUMENT, false);
        history.assertOpenTimes("refreshed");

        recent.remember(first, DOCUMENT, true);
        history.assertOpenTimes("reopened");
    }

    @Test
    void rollsBackAnIncompleteHomeMigrationAndRetriesAfterRepair() throws Exception {
        RecentFixture history = getRecentFixture();
        RecentNotebooks recent = getProfile().recent();
        history.applyMigrationFixture("block-position-table.sql");

        assertThrows(IOException.class, () -> recent.savePage(DOCUMENT, 4));
        history.assertMigrationState("rolled-back");

        history.applyMigrationFixture("allow-position-table.sql");
        recent.savePage(DOCUMENT, 4);
        history.assertMigrationState("complete");
        assertEquals(4, recent.savedPage(DOCUMENT));
    }
}
