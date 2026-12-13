package org.dustyroom.notes.fe;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SaveMemoryTest {
    @Test
    void exhaustedHeapDuringTiffEncodingRestoresTheEditorAndAllowsQuit(@TempDir Path profile) throws Exception {
        SaveMemoryProbe.verifyInSmallHeap(profile);
    }
}
