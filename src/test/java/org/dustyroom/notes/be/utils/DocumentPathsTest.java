package org.dustyroom.notes.be.utils;

import java.nio.file.Path;
import java.util.List;
import org.dustyroom.notes.support.ProfileTestBase;
import org.dustyroom.notes.support.persistence.DestinationFiles;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class DocumentPathsTest extends ProfileTestBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/persistence/destinations.csv", numLinesToSkip = 1)
    void matchesTheWrittenEntryAndTheSourceOpenedByTheReader(String label, String layout, String first,
                                                            String second, boolean sameWrite, boolean mayWrite, boolean sameRead) throws Exception {
        DestinationFiles files = new DestinationFiles(workspace, first, second);
        files.prepare(layout);
        Path target = files.getTarget();
        Path requested = files.getRequested();

        assertEquals(sameWrite, DocumentPaths.sameDestination(target, requested));
        assertEquals(mayWrite, DocumentPaths.mayShareDestination(target, requested));
        assertEquals(sameRead, DocumentPaths.readsDestination(target, requested));
        assertSame(sameRead ? target : null, DocumentPaths.pendingDestination(List.of(target), requested));
        assertSame(sameRead ? target : requested, DocumentPaths.pendingDestination(List.of(target, requested), requested));
    }
}
