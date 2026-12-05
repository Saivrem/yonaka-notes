package org.dustyroom.notes.fe;

import org.dustyroom.notes.support.ProfileTestBase;
import org.dustyroom.notes.support.editor.BackgroundForm;
import org.junit.jupiter.api.Test;

class BackgroundManagerTest extends ProfileTestBase {
    @Test
    void previewsLegacyBackgroundAndSavesEdits() throws Exception {
        BackgroundForm edit = resources.json("editor/paper/background-edit.json", BackgroundForm.class);
        BackgroundManagerFixture manager = resource(BackgroundManagerFixture.class,
                () -> new BackgroundManagerFixture(workspace));
        manager.preview("lesson", edit);
        manager.save(edit);
        manager.assertStored(edit);
    }
}
