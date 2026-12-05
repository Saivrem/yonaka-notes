package org.dustyroom.notes.fe;

import java.awt.Color;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import javax.swing.*;
import org.dustyroom.notes.be.persistence.BackgroundLibrary;
import org.dustyroom.notes.be.persistence.BackgroundEntry;
import org.dustyroom.notes.be.utils.RasterImages;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class BackgroundManagerTest {
    @Test
    void previewsLegacyBackgroundAndSavesEdits(@TempDir Path directory) throws Exception {
        Path image = directory.resolve("lesson.png");
        ImageIO.write(RasterImages.filled(16, 20, Color.GRAY), "PNG", image.toFile());
        Files.copy(image, directory.resolve("broken.png"));
        Files.writeString(directory.resolve("broken.png.properties"), "title=\\uZZZZ");
        byte[] expected = Files.readAllBytes(image);
        BackgroundLibrary library = new BackgroundLibrary(directory);
        JRootPane root = new JRootPane();
        CountDownLatch previewed = new CountDownLatch(1);
        CountDownLatch saved = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            BackgroundManager manager = new BackgroundManager(library);
            root.setContentPane(manager);
            JTextField title = EditorComponents.find(manager, JTextField.class);
            title.addPropertyChangeListener("enabled", event -> {
                if (title.isEnabled()) {
                    if ("lesson".equals(title.getText())) {
                        previewed.countDown();
                    } else if ("Урок".equals(title.getText())) {
                        saved.countDown();
                    }
                }
            });
        });
        assertTrue(previewed.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
            EditorComponents.find(root, JTextField.class).setText("Урок");
            EditorComponents.find(root, JTextArea.class).setText("かな");
            AbstractButton save = EditorComponents.button(root, "Save");
            assertTrue(save.isEnabled());
            save.doClick();
        });
        assertTrue(saved.await(5, TimeUnit.SECONDS));
        BackgroundEntry stored = new BackgroundLibrary(directory).entries().getFirst();
        assertEquals("Урок", stored.getTitle());
        assertEquals("かな", stored.getDescription());
        assertArrayEquals(expected, Files.readAllBytes(image));
    }
}
