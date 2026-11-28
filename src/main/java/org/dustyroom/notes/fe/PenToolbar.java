package org.dustyroom.notes.fe;

import java.awt.*;
import java.nio.file.Path;
import java.util.function.Supplier;
import javax.swing.*;
import org.dustyroom.notes.be.models.StrokeSize;
import org.dustyroom.notes.be.models.DrawingTool;
import org.dustyroom.notes.be.models.Paper;

final class PenToolbar extends JPanel {
    private boolean syncingPaper;

    PenToolbar(PageCanvas page, NotebookFiles files, Supplier<Path> chooseImage) {
        super(new BorderLayout());
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEADING, 5, 4));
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
                showColor(palette, custom, selected);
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
        ButtonGroup toolSelection = new ButtonGroup();
        JComboBox<StrokeSize> size = new JComboBox<>(StrokeSize.values());
        for (DrawingTool tool : DrawingTool.values()) {
            String name = switch (tool) {
                case PEN -> "Pen";
                case PENCIL -> "Pencil";
                case HIGHLIGHTER -> "Highlighter";
                case ERASER -> "Eraser";
            };
            String glyph = switch (tool) {
                case PEN -> "✎";
                case PENCIL -> "Pencil";
                case HIGHLIGHTER -> "▰";
                case ERASER -> "⌫";
            };
            JToggleButton button = new JToggleButton(glyph, tool == DrawingTool.PEN);
            button.setToolTipText(name);
            button.getAccessibleContext().setAccessibleName(name);
            button.addActionListener(event -> {
                page.selectTool(tool);
                size.setEnabled(true);
                opacity.setModel(new SpinnerNumberModel(page.opacity(), 0, tool.maximumOpacity, 1));
                for (Component control : colors.getComponents()) {
                    control.setEnabled(tool != DrawingTool.ERASER);
                }
                showColor(palette, custom, page.penColor());
            });
            toolSelection.add(button);
            tools.add(button);
        }
        JToggleButton select = new JToggleButton(new Icon() {
            public int getIconWidth() { return 20; }
            public int getIconHeight() { return 16; }
            public void paintIcon(Component component, Graphics graphics, int x, int y) {
                Graphics2D border = (Graphics2D) graphics.create();
                try {
                    border.setColor(component.getForeground());
                    border.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10,
                            new float[]{3, 2}, 0));
                    border.drawRect(x + 1, y + 1, 17, 13);
                } finally {
                    border.dispose();
                }
            }
        });
        select.setToolTipText("Выделение");
        select.getAccessibleContext().setAccessibleName("Выделение");
        select.addActionListener(event -> {
            page.selectInk();
            size.setEnabled(false);
            for (Component control : colors.getComponents()) {
                control.setEnabled(false);
            }
        });
        toolSelection.add(select);
        tools.add(select);
        size.setSelectedItem(StrokeSize.DEFAULT);
        size.addActionListener(event -> page.setPenWidth(((StrokeSize) size.getSelectedItem()).maximum()));
        JLabel label = new JLabel("Size");
        label.setLabelFor(size);
        tools.add(label);
        tools.add(size);
        historyButton(tools, "↶", page.undo);
        historyButton(tools, "↷", page.redo);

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

    private static void showColor(ButtonGroup palette, JButton custom, Color selected) {
        for (AbstractButton sample : java.util.Collections.list(palette.getElements())) {
            if (selected.equals(sample.getBackground())) {
                sample.setSelected(true);
                custom.setIcon(null);
                return;
            }
        }
        palette.clearSelection();
        custom.setIcon(colorIcon(selected));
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
