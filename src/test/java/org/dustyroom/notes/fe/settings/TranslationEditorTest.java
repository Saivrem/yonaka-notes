package org.dustyroom.notes.fe.settings;

import java.nio.file.Path;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.i18n.TranslationFiles;
import org.dustyroom.notes.be.models.i18n.Language;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.dustyroom.notes.support.FixtureFiles.LANGUAGES;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TranslationEditorTest {
    @Test
    void switchingLabelsKeepsDraftEditsAndLeavesTheOriginalIntact(@TempDir Path directory) throws Exception {
        Language original = TranslationFiles.read(LANGUAGES.copy("editor/original.json", directory.resolve("private.json")));
        Language unchanged = LANGUAGES.json("editor/original.json", Language.class);
        Language edited = LANGUAGES.json("editor/edited.json", Language.class);
        SwingUtilities.invokeAndWait(() -> {
            TranslationEditorFixture editor = new TranslationEditorFixture(original);
            editor.select("file.new", unchanged.messages().get("file.new"));
            editor.edit(edited.messages().get("file.new"));
            editor.select("ui.cancel", "Cancel");
            editor.select("file.new", edited.messages().get("file.new"));
            assertEquals(edited, editor.draft());
            assertEquals(unchanged, original);
        });
    }
}
