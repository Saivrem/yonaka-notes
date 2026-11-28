package org.dustyroom.notes.fe;

import java.awt.*;
import java.util.EnumMap;
import javax.swing.*;
import org.dustyroom.notes.be.models.DrawingTool;

final class PenToolbar extends JPanel {
    final JMenu ink = new JMenu("Ink");
    final JMenuItem select = new JMenuItem("Выделение");

    PenToolbar(PageCanvas page) {
        super(new BorderLayout());
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 3));
        add(tools, BorderLayout.WEST);
        JButton picker = new JButton("⌄");
        tools.add(picker);
        JPopupMenu menu = new JPopupMenu();
        picker.setComponentPopupMenu(menu);
        picker.addActionListener(event -> menu.show(picker, 0, picker.getHeight()));

        WidthSlider width = new WidthSlider(page);
        tools.add(width);
        JPanel history = new JPanel(new FlowLayout(FlowLayout.TRAILING, 4, 3));
        add(history, BorderLayout.EAST);
        historyButton(history, "↶", page.undo);
        historyButton(history, "↷", page.redo);

        addColor(page, "Black", Color.BLACK);
        addColor(page, "Red", new Color(159, 66, 58));
        addColor(page, "Blue", new Color(65, 102, 151));
        ink.add("Другой цвет…").addActionListener(event -> {
            Color selected = JColorChooser.showDialog(this, "Другой цвет", page.penColor(), false);
            if (selected != null) {
                page.setPenColor(selected);
            }
        });
        ink.add("Непрозрачность…").addActionListener(event -> {
            JSpinner value = new JSpinner(new SpinnerNumberModel(page.opacity(), 0, page.tool().maximumOpacity, 1));
            if (JOptionPane.showConfirmDialog(this, value, "Непрозрачность, %", JOptionPane.OK_CANCEL_OPTION)
                    == JOptionPane.OK_OPTION) {
                page.setOpacity((int) value.getValue());
            }
        });

        EnumMap<DrawingTool, JMenuItem> choices = new EnumMap<>(DrawingTool.class);
        Runnable refresh = () -> {
            DrawingTool tool = page.tool();
            picker.setIcon(new ToolIcon(tool));
            picker.setToolTipText("Drawing tool: " + tool);
            picker.getAccessibleContext().setAccessibleName(picker.getToolTipText());
            width.setEnabled(!page.selecting() && page.isEnabled());
            width.repaint();
            ink.setEnabled(width.isEnabled() && tool != DrawingTool.ERASER);
            select.setEnabled(page.isEnabled());
            picker.setEnabled(page.isEnabled());
            choices.forEach((choice, item) -> item.setSelected(!page.selecting() && choice == tool));
        };
        for (DrawingTool tool : DrawingTool.values()) {
            String name = tool.name().charAt(0) + tool.name().substring(1).toLowerCase(java.util.Locale.ROOT);
            JMenuItem item = new JMenuItem(new ToolIcon(tool));
            item.setHorizontalAlignment(SwingConstants.CENTER);
            item.setMargin(new Insets(2, 2, 2, 2));
            item.setPreferredSize(new Dimension(44, 44));
            item.setToolTipText(name);
            item.getAccessibleContext().setAccessibleName(name);
            item.addActionListener(event -> {
                page.selectTool(tool);
                refresh.run();
            });
            choices.put(tool, item);
            menu.add(item);
        }
        select.addActionListener(event -> {
            page.selectInk();
            refresh.run();
        });
        page.addPropertyChangeListener("enabled", event -> refresh.run());
        refresh.run();
    }

    private void addColor(PageCanvas page, String name, Color color) {
        ink.add(name).addActionListener(event -> page.setPenColor(color));
    }

    private static void historyButton(JPanel panel, String glyph, Action action) {
        JButton button = new JButton(action);
        button.setText(glyph);
        button.getAccessibleContext().setAccessibleName((String) action.getValue(Action.NAME));
        panel.add(button);
    }
}
