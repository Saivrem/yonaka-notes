package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.nio.file.Path;
import org.dustyroom.notes.support.persistence.PersistenceTestBase;
import org.dustyroom.notes.support.persistence.RecentFixture;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RecentNotebooksTest extends PersistenceTestBase {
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
