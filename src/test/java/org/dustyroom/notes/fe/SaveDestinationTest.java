package org.dustyroom.notes.fe;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

class SaveDestinationTest extends FileWorkflowBase {
    @Test
    void anotherNotebookCannotClaimThePendingFirstSave() throws Exception {
        editor().launchWithInk();
        saves().choosePendingNameInSecondNotebook();
        saves().assertOnlyFirstNotebookPublished();
    }

    @Test
    void newSaveAndRetryKeepAFileCreatedAfterChoosingThePath() throws Exception {
        editor().launchWithInk();
        saves().occupyDestinationBeforePublication("home/blue-ink.tif");
        saves().retryOccupiedDestination();
        saves().assertOccupiedFileUnchanged("home/blue-ink.tif");
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/files/failed-destinations.csv", numLinesToSkip = 1)
    void discardingAFailedSaveResumesAnUnprovenAlias(String label, String first, String second) throws Exception {
        saves().queueTwoPossibleDestinations(first, second);
        saves().discardFirstDestination(first);
    }
}
