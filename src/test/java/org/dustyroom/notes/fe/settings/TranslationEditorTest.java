package org.dustyroom.notes.fe.settings;

import java.nio.file.Path;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.i18n.TranslationFiles;
import org.dustyroom.notes.be.models.i18n.Language;
import org.dustyroom.notes.support.languages.TranslationEditorFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.dustyroom.notes.support.languages.CatalogChecks.parseCatalog;
import static org.dustyroom.notes.support.FixtureFiles.LANGUAGES;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TranslationEditorTest {
    @Test
    void switchingLabelsKeepsDraftEditsAndLeavesTheOriginalIntact(@TempDir Path directory) throws Exception {
        Language original = TranslationFiles.read(LANGUAGES.copy("editor/original.json", directory.resolve("private.json")));
        Language unchanged = parseCatalog("editor/original.json");
        Language edited = parseCatalog("editor/edited.json");
        SwingUtilities.invokeAndWait(() -> {
            TranslationEditor editor = new TranslationEditor(original);
            TranslationEditorFixture fields = new TranslationEditorFixture(editor);
            fields.select("file.new", unchanged.getMessages().get("file.new"));
            fields.edit(edited.getMessages().get("file.new"));
            fields.select("ui.cancel", "Cancel");
            fields.select("file.new", edited.getMessages().get("file.new"));
            assertEquals(edited, editor.translation());
            assertEquals(unchanged, original);
        });
    }
}
