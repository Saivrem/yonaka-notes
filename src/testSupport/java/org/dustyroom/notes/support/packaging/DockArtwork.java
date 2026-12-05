package org.dustyroom.notes.support.packaging;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.Map;
import javax.imageio.ImageIO;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import static org.junit.jupiter.api.Assertions.assertEquals;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class DockArtwork {
    public static Map<String, Integer> samplePlate(Path directory) throws Exception {
        Path png = directory.resolve("dock.png");
        Process conversion = new ProcessBuilder("sips", "-s", "format", "png",
                "packaging/branding/yonaka-notes.icns", "--out", png.toString()).inheritIO().start();
        try {
            assertEquals(0, conversion.waitFor(), "ICNS to PNG");
        } finally {
            conversion.destroy();
        }
        BufferedImage icon = ImageIO.read(png.toFile());
        int corner = icon.getWidth() / 8;
        return Map.of("corner", icon.getRGB(corner, corner) >>> 24, "edge", icon.getRGB(corner, icon.getHeight() / 2) >>> 24);
    }
}
