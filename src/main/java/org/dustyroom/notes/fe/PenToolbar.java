package org.dustyroom.notes.fe;

import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.nio.file.Path;
import java.util.function.Supplier;
import javax.swing.*;
import org.dustyroom.notes.be.models.StrokeSize;
import org.dustyroom.notes.be.models.Paper;

final class PenToolbar extends JPanel {
    private boolean syncingPaper;

    PenToolbar(PageCanvas page, NotebookFiles files, Supplier<Path> chooseImage) {
        super(new BorderLayout());
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEADING, 5, 4));
        JToggleButton pen = new JToggleButton("✎", true);
        pen.setToolTipText("Pen");
        pen.getAccessibleContext().setAccessibleName("Pen");
        ButtonGroup toolSelection = new ButtonGroup();
        toolSelection.add(pen);
        pen.addActionListener(event -> page.setEraser(false));
        tools.add(pen);

        JComboBox<StrokeSize> size = new JComboBox<>(StrokeSize.values());
        size.setSelectedItem(StrokeSize.DEFAULT);
        size.addActionListener(event -> page.setPenWidth(((StrokeSize) size.getSelectedItem()).maximum()));
        JLabel label = new JLabel("Size");
        label.setLabelFor(size);
        tools.add(label);
        tools.add(size);
        placeholder(tools, "▰", "Marker");
        JToggleButton eraser = new JToggleButton("⌫");
        eraser.setToolTipText("Eraser");
        eraser.getAccessibleContext().setAccessibleName("Eraser");
        eraser.addActionListener(event -> page.setEraser(true));
        toolSelection.add(eraser);
        tools.add(eraser);
        placeholder(tools, "↶", "Undo");
        placeholder(tools, "↷", "Redo");
        tools.add(swatch("Black", Color.BLACK, true));
        tools.add(swatch("Red", new Color(159, 66, 58), false));
        tools.add(swatch("Blue", new Color(65, 102, 151), false));
        add(tools);
        JComboBox<Paper> paper = new JComboBox<>(Paper.values());
        JLabel paperLabel = new JLabel("Paper");
        paperLabel.setLabelFor(paper);
        JPanel paperTools = new JPanel(new FlowLayout(FlowLayout.LEADING, 5, 2));
        paperTools.add(paperLabel);
        paperTools.add(paper);
        JButton apply = new JButton("Apply to notebook");
        apply.addActionListener(event -> files.applyPaperToNotebook());
        paperTools.add(apply);
        add(paperTools, BorderLayout.SOUTH);
        Runnable syncPaper = () -> {
            Paper active = page.notebook().paper(page.notebook().currentIndex());
            syncingPaper = true;
            try {
                paper.setSelectedItem(active);
            } finally {
                syncingPaper = false;
            }
            paper.setEnabled(files.isEnabled());
            apply.setEnabled(files.isEnabled() && active != Paper.IMAGE);
        };
        paper.addActionListener(event -> {
            if (syncingPaper) {
                return;
            }
            Paper selected = (Paper) paper.getSelectedItem();
            if (selected == Paper.IMAGE) {
                files.importPaper(chooseImage.get());
                syncPaper.run();
            } else {
                files.changePaper(selected);
            }
        });
        files.addPropertyChangeListener("enabled", event -> syncPaper.run());
        syncPaper.run();

        JLabel zoom = new JLabel();
        Runnable updateZoom = () -> zoom.setText("%d%%".formatted(Math.round(page.scale() * 100)));
        page.addPropertyChangeListener("page", event -> {
            syncPaper.run();
            updateZoom.run();
        });
        page.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                updateZoom.run();
            }
        });
        updateZoom.run();
        zoom.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 10));
        add(zoom, BorderLayout.EAST);
    }

    private static void placeholder(JPanel tools, String glyph, String name) {
        JButton button = new JButton(glyph);
        button.setEnabled(false);
        button.setToolTipText(name);
        button.getAccessibleContext().setAccessibleName(name);
        tools.add(button);
    }

    private static JComponent swatch(String name, Color color, boolean selected) {
        Icon icon = new Icon() {
            public int getIconWidth() { return 24; }
            public int getIconHeight() { return 24; }
            public void paintIcon(Component c, Graphics graphics, int x, int y) {
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    if (selected) {
                        g.setColor(c.getForeground());
                        g.drawOval(x + 1, y + 1, 21, 21);
                    }
                    g.setColor(color);
                    g.fillOval(x + 4, y + 4, 16, 16);
                } finally {
                    g.dispose();
                }
            }
        };
        JLabel sample = new JLabel(icon);
        sample.setToolTipText(name);
        sample.getAccessibleContext().setAccessibleName(name);
        sample.setEnabled(selected);
        sample.setDisabledIcon(icon);
        return sample;
    }
}
