package org.dustyroom.notes.fe;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

class SaveDestinationTest extends FileWorkflowBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/files/failed-destinations.csv", numLinesToSkip = 1)
    void discardingAFailedSaveResumesAnUnprovenAlias(String label, String first, String second) throws Exception {
        drafts().queueTwoPossibleDestinations(first, second);
        drafts().discardFirstDestination(first);
    }
}
