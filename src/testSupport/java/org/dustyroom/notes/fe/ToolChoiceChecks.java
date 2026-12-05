package org.dustyroom.notes.fe;

import com.formdev.flatlaf.FlatPropertiesLaf;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Properties;
import javax.swing.JComponent;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.models.DrawingTool;
import org.dustyroom.notes.support.editor.Edt;

import static org.junit.jupiter.api.Assertions.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class ToolChoiceChecks {
    static void assertToolStates(String theme) throws Exception {
        Edt.run(() -> {
            LookAndFeel original = UIManager.getLookAndFeel();
            try {
                Properties palette = new Properties();
                try (InputStream input = Appearance.class.getResourceAsStream(theme + ".properties")) {
                    palette.load(input);
                }
                UIManager.setLookAndFeel(new FlatPropertiesLaf(theme, palette));
                for (DrawingTool tool : DrawingTool.values()) {
                    checkRow(tool);
                }
            } finally {
                UIManager.setLookAndFeel(original);
            }
        });
    }

    private static void checkRow(DrawingTool tool) {
        ToolChoice row = new ToolChoice(tool);
        row.setSize(60, 44);
        row.setSelected(true);
        BufferedImage selected = render(row);
        int accent = UIManager.getColor("List.selectionBackground").getRGB();
        assertEquals(accent, selected.getRGB(20, 3));
        row.setSelected(false);
        row.setArmed(true);
        BufferedImage armed = render(row);
        assertEquals(accent, armed.getRGB(10, 10));
        int foreground = UIManager.getColor("List.selectionForeground").getRGB();
        Rectangle ink = new Rectangle();
        boolean found = false;
        for (int y = 6; y < 38; y++) {
            for (int x = 6; x < 54; x++) {
                if (armed.getRGB(x, y) == foreground) {
                    if (!found) {
                        ink.setLocation(x, y);
                        found = true;
                    }
                    ink.add(x, y);
                }
            }
        }
        assertTrue(found, tool.name());
        assertEquals(30, ink.getCenterX(), 2);
        assertEquals(22, ink.getCenterY(), 2);
    }

    private static BufferedImage render(JComponent component) {
        BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            component.paint(graphics);
        } finally {
            graphics.dispose();
        }
        return image;
    }
}
