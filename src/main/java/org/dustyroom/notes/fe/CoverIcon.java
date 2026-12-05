package org.dustyroom.notes.fe;

import java.awt.*;
import java.awt.image.BufferedImage;
import javax.swing.Icon;
import javax.swing.UIManager;
import lombok.Value;

@Value
class CoverIcon implements Icon {
    BufferedImage image;
    int iconWidth;
    int iconHeight;

    @Override
    public void paintIcon(Component component, Graphics graphics, int x, int y) {
        if (image == null) return;
        double scale = Math.min((double) iconWidth / image.getWidth(), (double) iconHeight / image.getHeight());
        int w = Math.max(1, (int) Math.round(image.getWidth() * scale));
        int h = Math.max(1, (int) Math.round(image.getHeight() * scale));
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setColor(UIManager.getColor("Panel.background"));
            g.fillRect(x, y, iconWidth, iconHeight);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(image, x + (iconWidth-w)/2, y + (iconHeight-h)/2, w, h, null);
        } finally { g.dispose(); }
    }
}
