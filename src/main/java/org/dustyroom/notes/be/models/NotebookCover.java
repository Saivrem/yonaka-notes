package org.dustyroom.notes.be.models;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Locale;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum NotebookCover {
    PAGE(0), INDIGO(0x384C78), FOREST(0x346055), CLAY(0xA75641), OCHRE(0xAE803A),
    PLUM(0x79566F), GRAPHITE(0x495159);

    private final int rgb;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static NotebookCover fromId(String id) {
        for (NotebookCover cover : values()) {
            if (cover.id().equals(id)) {
                return cover;
            }
        }
        return PAGE;
    }

    /** Draw a cloth binding, recessed spine and a small foil border at thumbnail resolution. */
    public BufferedImage thumbnail() {
        BufferedImage image = new BufferedImage(120, 160, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (this == PAGE) {
                g.setColor(new Color(0xF6F2E9));
                g.fillRoundRect(2, 1, 116, 157, 6, 6);
                g.setColor(new Color(0xB6C6CD));
                for (int y = 30; y < 142; y += 13) {
                    g.drawLine(13, y, 107, y);
                }
                return image;
            }
            Color cloth = new Color(rgb);
            g.setColor(cloth.darker());
            g.fillRoundRect(1, 1, 118, 158, 9, 9);
            g.setColor(cloth);
            g.fillRoundRect(7, 1, 111, 155, 8, 8);
            g.setColor(new Color(255, 255, 255, 45));
            g.drawLine(10, 3, 10, 152);
            g.setColor(new Color(246, 223, 171, 168));
            g.drawRoundRect(19, 12, 88, 132, 4, 4);
            g.fillRect(48, 62, 30, 2);
            g.fillRect(56, 69, 14, 1);
            return image;
        } finally {
            g.dispose();
        }
    }
}
