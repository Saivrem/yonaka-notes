package org.dustyroom.notes.fe;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

class SaveMemoryTest {
    @Test
    void exhaustedHeapDuringTiffEncodingRestoresTheEditorAndAllowsQuit(@TempDir Path profile) throws Exception {
        SaveMemoryProbe.verifySave(profile);
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/editor/files/append-memory.csv", numLinesToSkip = 1)
    void exhaustedHeapDuringAppendReleasesTemporaryLayersBeforeQuit(String scenario, String action, @TempDir Path profile)
            throws Exception {
        SaveMemoryProbe.verifyAppend(profile, action);
    }
}
