package org.dustyroom.notes.fe;

import java.nio.file.Path;
import org.dustyroom.notes.support.FixtureFiles;
import org.dustyroom.notes.support.packaging.DockArtwork;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;

@EnabledOnOs(OS.MAC)
class MacDockIconTest {
    @Test
    void dockArtworkHasTheRounderCornerForTheSystemPlate(@TempDir Path directory) throws Exception {
        assertEquals(FixtureFiles.ROOT.jsonMap("dock/plate-alpha.json", Integer.class), DockArtwork.samplePlate(directory));
    }
}
