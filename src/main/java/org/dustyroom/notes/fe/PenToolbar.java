package org.dustyroom.notes.fe;

import java.awt.*;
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
        historyButton(tools, "↶", page.undo);
        historyButton(tools, "↷", page.redo);
        add(tools, BorderLayout.NORTH);

        JPanel colors = new JPanel(new FlowLayout(FlowLayout.LEADING, 5, 2));
        ButtonGroup palette = new ButtonGroup();
        JButton custom = new JButton("Другой цвет…");
        for (JToggleButton sample : new JToggleButton[]{
                swatch("Black", Color.BLACK), swatch("Red", new Color(159, 66, 58)),
                swatch("Blue", new Color(65, 102, 151))}) {
            palette.add(sample);
            colors.add(sample);
            sample.setSelected(sample.getBackground().equals(page.penColor()));
            sample.addActionListener(event -> {
                page.setPenColor(sample.getBackground());
                custom.setIcon(null);
            });
        }
        custom.addActionListener(event -> {
            Color selected = JColorChooser.showDialog(this, "Другой цвет", page.penColor(), false);
            if (selected != null) {
                page.setPenColor(selected);
                palette.clearSelection();
                custom.setIcon(colorIcon(selected));
                for (AbstractButton sample : java.util.Collections.list(palette.getElements())) {
                    if (selected.equals(sample.getBackground())) {
                        sample.setSelected(true);
                        custom.setIcon(null);
                        break;
                    }
                }
            }
        });
        colors.add(custom);
        JSpinner opacity = new JSpinner(new SpinnerNumberModel(100, 0, 100, 1));
        opacity.addChangeListener(event -> page.setOpacity((int) opacity.getValue()));
        JLabel opacityLabel = new JLabel("Непрозрачность, %");
        opacityLabel.setLabelFor(opacity);
        colors.add(opacityLabel);
        colors.add(opacity);
        add(colors);
        JComboBox<Paper> paper = new JComboBox<>(Paper.values());
        JLabel paperLabel = new JLabel("Paper");
        paperLabel.setLabelFor(paper);
        JPanel paperTools = new JPanel(new FlowLayout(FlowLayout.LEADING, 5, 2));
        paperTools.add(paperLabel);
        paperTools.add(paper);
        JButton adjust = new JButton("Adjust Image…");
        adjust.addActionListener(event -> files.adjustImage());
        paperTools.add(adjust);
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
            adjust.setVisible(active == Paper.IMAGE);
            adjust.setEnabled(files.isEnabled());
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

        page.addPropertyChangeListener("page", event -> syncPaper.run());
    }

    private static void historyButton(JPanel tools, String glyph, Action action) {
        JButton button = new JButton(action);
        button.setText(glyph);
        button.getAccessibleContext().setAccessibleName((String) action.getValue(Action.NAME));
        tools.add(button);
    }

    private static void placeholder(JPanel tools, String glyph, String name) {
        JButton button = new JButton(glyph);
        button.setEnabled(false);
        button.setToolTipText(name);
        button.getAccessibleContext().setAccessibleName(name);
        tools.add(button);
    }

    private static JToggleButton swatch(String name, Color color) {
        JToggleButton sample = new JToggleButton(colorIcon(color));
        sample.setBackground(color);
        sample.setContentAreaFilled(false);
        sample.setMargin(new Insets(0, 1, 0, 1));
        sample.setToolTipText(name);
        sample.getAccessibleContext().setAccessibleName(name);
        return sample;
    }

    private static Icon colorIcon(Color color) {
        return new Icon() {
            public int getIconWidth() { return 24; }
            public int getIconHeight() { return 24; }
            public void paintIcon(Component c, Graphics graphics, int x, int y) {
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    if (c instanceof JToggleButton button && button.isSelected()) {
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
    }
}
