package org.dustyroom.notes.fe;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import javax.swing.*;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.services.PaperRenderer;
import org.dustyroom.notes.fe.i18n.UiText;

final class PaperPicker extends JButton {
    PaperPicker(PageCanvas page, NotebookFiles files) {
        super("⌄");
        EditorButton.size(this);
        JPopupMenu menu = new JPopupMenu();
        ButtonGroup group = new ButtonGroup();
        EnumMap<Paper, JRadioButtonMenuItem> choices = new EnumMap<>(Paper.class);
        for (Paper paper : List.of(Paper.PLAIN, Paper.DOTS, Paper.RULED, Paper.GRID)) {
            JRadioButtonMenuItem item = UiText.radioItem(key(paper));
            item.addActionListener(event -> files.changePaper(paper));
            group.add(item);
            menu.add(item);
            choices.put(paper, item);
        }
        setComponentPopupMenu(menu);
        addActionListener(event -> menu.show(this, getWidth() - menu.getPreferredSize().width, getHeight()));
        Runnable refresh = () -> {
            Notebook notebook = page.notebook();
            int index = notebook.currentIndex();
            Paper paper = notebook.paper(index);
            if (paper == Paper.IMAGE) {
                group.clearSelection();
            } else {
                choices.get(paper).setSelected(true);
            }
            setIcon(new Sample(paper, paper == Paper.IMAGE ? notebook.cachedBackground(index) : null));
            UiText.bind(this, "description", button -> {
                String name = I18n.text("page.paper") + " — " + I18n.text(key(paper));
                button.setToolTipText(name);
                button.getAccessibleContext().setAccessibleName(name);
            });
        };
        page.addPropertyChangeListener("page", event -> refresh.run());
        files.addPropertyChangeListener("enabled", event -> setEnabled(files.isEnabled()));
        refresh.run();
    }

    private static String key(Paper paper) {
        return "paper." + paper.name().toLowerCase(Locale.ROOT);
    }

    private record Sample(Paper paper, BufferedImage background) implements Icon {
        public int getIconWidth() { return 24; }
        public int getIconHeight() { return 24; }

        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics2D pen = (Graphics2D) graphics.create();
            try {
                int width = 22;
                int height = 22;
                if (background != null) {
                    double scale = 22.0 / Math.max(background.getWidth(), background.getHeight());
                    width = Math.max(1, (int) Math.round(background.getWidth() * scale));
                    height = Math.max(1, (int) Math.round(background.getHeight() * scale));
                }
                pen.translate(x + (24 - width) / 2, y + (24 - height) / 2);
                int sampleWidth = width * 3;
                int sampleHeight = height * 3;
                AffineTransform placement = pen.getTransform();
                SheetDisplay.paint(pen, width, height, sample -> {
                    sample.scale(1.0 / 3, 1.0 / 3);
                    sample.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    sample.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    PaperRenderer.paintBackground(sample, background, paper, sampleWidth, sampleHeight, 1);
                });
                pen.setTransform(placement);
                pen.setColor(component.getForeground());
                pen.drawRect(0, 0, width - 1, height - 1);
            } finally {
                pen.dispose();
            }
        }
    }
}
