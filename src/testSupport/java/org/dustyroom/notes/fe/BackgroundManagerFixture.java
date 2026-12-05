package org.dustyroom.notes.fe;

import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.AbstractButton;
import javax.swing.JRootPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.persistence.BackgroundEntry;
import org.dustyroom.notes.be.persistence.BackgroundLibrary;
import org.dustyroom.notes.support.FixtureFiles;
import org.dustyroom.notes.support.editor.BackgroundForm;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.editor.Edt;

import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
final class BackgroundManagerFixture {
    private final Path directory;
    private final CountDownLatch saved = new CountDownLatch(1);
    private JRootPane root;

    void preview(String originalTitle, BackgroundForm edit) throws Exception {
        FixtureFiles.ROOT.copy("editor/images/lesson.png", directory.resolve(originalTitle + ".png"));
        FixtureFiles.ROOT.copy("editor/images/lesson.png", directory.resolve("broken.png"));
        FixtureFiles.ROOT.copy("editor/images/broken.png.properties", directory.resolve("broken.png.properties"));
        CountDownLatch previewed = new CountDownLatch(1);
        Edt.run(() -> {
            root = new JRootPane();
            BackgroundManager manager = new BackgroundManager(new BackgroundLibrary(directory));
            root.setContentPane(manager);
            JTextField title = EditorComponents.find(manager, JTextField.class);
            title.addPropertyChangeListener("enabled", event -> {
                if (title.isEnabled() && originalTitle.equals(title.getText())) {
                    previewed.countDown();
                } else if (title.isEnabled() && edit.getTitle().equals(title.getText())) {
                    saved.countDown();
                }
            });
        });
        assertTrue(previewed.await(5, TimeUnit.SECONDS), originalTitle);
    }

    void save(BackgroundForm form) throws Exception {
        Edt.run(() -> {
            EditorComponents.find(root, JTextField.class).setText(form.getTitle());
            EditorComponents.find(root, JTextArea.class).setText(form.getDescription());
            AbstractButton save = EditorComponents.button(root, "Save");
            assertTrue(save.isEnabled());
            save.doClick();
        });
        assertTrue(saved.await(5, TimeUnit.SECONDS), "Background saved");
    }

    void assertStored(BackgroundForm expected) throws Exception {
        BackgroundEntry stored = new BackgroundLibrary(directory).entries().getFirst();
        assertEquals(expected, new BackgroundForm(stored.getTitle(), stored.getDescription()));
        FixtureFiles.ROOT.assertBytes("editor/images/lesson.png", stored.getFile());
    }
}
