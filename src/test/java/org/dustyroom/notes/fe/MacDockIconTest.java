package org.dustyroom.notes.fe;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;

@EnabledOnOs(OS.MAC)
class MacDockIconTest {
    @Test
    void dockArtworkHasTheRounderCornerForTheSystemPlate(@TempDir Path directory) throws Exception {
        Path png = directory.resolve("dock.png");
        Process conversion = new ProcessBuilder("sips", "-s", "format", "png",
                "packaging/branding/yonaka-notes.icns", "--out", png.toString()).inheritIO().start();
        assertEquals(0, conversion.waitFor());

        BufferedImage icon = ImageIO.read(png.toFile());
        int corner = icon.getWidth() / 8;
        assertEquals(0, icon.getRGB(corner, corner) >>> 24);
        assertEquals(255, icon.getRGB(corner, icon.getHeight() / 2) >>> 24);
    }
}
