package org.dustyroom.notes.be.utils;

import org.dustyroom.notes.support.ProfileTestBase;
import org.dustyroom.notes.support.persistence.DestinationFiles;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DocumentPathsTest extends ProfileTestBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/persistence/destinations.csv", numLinesToSkip = 1)
    void matchesTheWrittenEntryAndTheSourceOpenedByTheReader(String label, String layout, String first,
                                                            String second, boolean sameWrite, boolean mayWrite, boolean sameRead) throws Exception {
        DestinationFiles files = new DestinationFiles(workspace, first, second);
        files.prepare(layout);
        assertEquals(sameWrite, DocumentPaths.sameDestination(files.getTarget(), files.getRequested()));
        assertEquals(mayWrite, DocumentPaths.mayShareDestination(files.getTarget(), files.getRequested()));
        assertEquals(sameRead, DocumentPaths.readsDestination(files.getTarget(), files.getRequested()));
    }
}
