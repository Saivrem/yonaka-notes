package org.dustyroom.notes.fe;

import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@Isolated("Refreshes the language of a visible save conflict")
class SaveFailureLanguageTest extends FileWorkflowBase {
    @ParameterizedTest(name = "{0}")
    @MethodSource("org.dustyroom.notes.support.languages.ShippedCatalogs#index")
    void switchingLanguageUpdatesTheWholeConflictMessage(String catalog) throws Exception {
        saves().failReplacementAfterMovingFolder("home/red-ink.tif");
        saves().retryAfterReplacement("home/blue-ink.tif");
        saves().assertConflictIn(catalog);
    }
}
