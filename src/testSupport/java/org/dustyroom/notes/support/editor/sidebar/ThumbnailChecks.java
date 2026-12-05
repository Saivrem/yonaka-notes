package org.dustyroom.notes.support.editor.sidebar;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.UIManager;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.support.notebook.RasterChecks;

import static org.junit.jupiter.api.Assertions.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ThumbnailChecks {
    public static void checkThinLine(Icon icon) {
        Object previous = UIManager.get("Notes.darkPaper");
        try {
            for (Color paper : new Color[]{null, new Color(14, 17, 23)}) {
                UIManager.put("Notes.darkPaper", paper);
                for (int scale : new int[]{1, 2}) {
                    BufferedImage image = render(icon, scale);
                    int blank = image.getRGB(0, 0) & 255;
                    for (int x = 5 * scale; x < 77 * scale; x++) {
                        int stroke = image.getRGB(x, 10 * scale) & 255;
                        assertTrue(Math.abs(blank - stroke) >= 30, "Missing line at x=" + x);
                    }
                }
            }
        } finally {
            UIManager.put("Notes.darkPaper", previous);
        }
    }

    public static <T> void assertPreview(JList<T> pages, int index, boolean left, boolean right) {
        BufferedImage image = render(previewIcon(pages, index), 1);
        assertEquals(left ? Color.BLACK.getRGB() : Color.WHITE.getRGB(), image.getRGB(21, 42));
        assertEquals(right ? Color.BLACK.getRGB() : Color.WHITE.getRGB(), image.getRGB(63, 42));
    }

    public static void assertMatches(Icon expected, Icon actual) {
        assertNotNull(actual);
        RasterChecks.assertPixels(render(expected, 2), render(actual, 2), "Sidebar thumbnail");
    }

    public static int centerPixel(Icon icon) {
        assertNotNull(icon);
        BufferedImage image = render(icon, 1);
        return image.getRGB(image.getWidth() / 2, image.getHeight() / 2);
    }

    public static <T> Icon previewIcon(JList<T> pages, int index) {
        Component cell = pages.getCellRenderer().getListCellRendererComponent(pages, pages.getModel().getElementAt(index),
                index, pages.isSelectedIndex(index), false);
        JLabel thumbnail = (JLabel) cell;
        assertEquals(Integer.toString(index + 1), thumbnail.getText());
        return thumbnail.getIcon();
    }

    private static BufferedImage render(Icon icon, int scale) {
        BufferedImage image = new BufferedImage(icon.getIconWidth() * scale, icon.getIconHeight() * scale,
                BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.scale(scale, scale);
            icon.paintIcon(null, graphics, 0, 0);
        } finally {
            graphics.dispose();
        }
        return image;
    }
}
