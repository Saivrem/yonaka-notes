package org.dustyroom.notes.fe;

import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.fe.i18n.UiText;
import java.awt.*;
import java.util.EnumMap;
import javax.swing.*;
import org.dustyroom.notes.be.models.DrawingTool;

final class PenToolbar extends JPanel {
    final JMenu ink = UiText.menu("ink.menu");
    final JMenuItem select = UiText.item("ink.select");

    PenToolbar(PageCanvas page, NotebookFiles files) {
        super(new BorderLayout());
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 3));
        add(tools, BorderLayout.WEST);
        JButton picker = new JButton("▾");
        EditorButton.size(picker);
        tools.add(picker);
        JPopupMenu menu = new JPopupMenu();
        picker.setComponentPopupMenu(menu);
        picker.addActionListener(event -> menu.show(picker, 0, picker.getHeight()));

        WidthSlider width = new WidthSlider(page);
        tools.add(width);

        JButton clear = new JButton(new ClearInkIcon());
        EditorButton.size(clear);
        UiText.tooltip(clear, "page.clear");
        UiText.accessible(clear, "page.clear");
        clear.addActionListener(event -> page.clearInk());
        tools.add(clear);
        Runnable updateClear = () -> clear.setEnabled(page.isEnabled() && files.isEnabled());
        files.addPropertyChangeListener("enabled", event -> updateClear.run());
        page.addPropertyChangeListener("enabled", event -> updateClear.run());
        updateClear.run();

        JPanel paper = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 3));
        PaperPicker preset = new PaperPicker(page, files);
        JLabel label = UiText.label("paper.preset");
        label.setLabelFor(preset);
        paper.add(label);
        paper.add(preset);
        add(paper, BorderLayout.EAST);

        addColor(page, "ink.black", Color.BLACK);
        addColor(page, "ink.red", new Color(159, 66, 58));
        addColor(page, "ink.blue", new Color(65, 102, 151));
        ink.add(UiText.item("ink.custom")).addActionListener(event -> {
            Color selected = JColorChooser.showDialog(this, I18n.text("ink.custom"), page.penColor(), false);
            if (selected != null) {
                page.setPenColor(selected);
            }
        });
        ink.add(UiText.item("ink.opacity")).addActionListener(event -> {
            JSpinner value = new JSpinner(new SpinnerNumberModel(page.opacity(), 0, page.tool().maximumOpacity, 1));
            if (JOptionPane.showConfirmDialog(this, value, I18n.text("ink.percent"), JOptionPane.OK_CANCEL_OPTION)
                    == JOptionPane.OK_OPTION) {
                page.setOpacity((int) value.getValue());
            }
        });

        EnumMap<DrawingTool, JMenuItem> choices = new EnumMap<>(DrawingTool.class);
        Runnable refresh = () -> {
            DrawingTool tool = page.tool();
            picker.setIcon(new ToolIcon(tool));
            String toolKey = "tool." + tool.name().toLowerCase(java.util.Locale.ROOT);
            UiText.bind(picker, "description", button -> {
                String text = I18n.text("ink.tool", I18n.text(toolKey));
                button.setToolTipText(text);
                button.getAccessibleContext().setAccessibleName(text);
            });
            width.setEnabled(!page.selecting() && page.isEnabled());
            width.repaint();
            ink.setEnabled(width.isEnabled() && tool != DrawingTool.ERASER);
            select.setEnabled(page.isEnabled());
            picker.setEnabled(page.isEnabled());
            choices.forEach((choice, item) -> item.setSelected(!page.selecting() && choice == tool));
        };
        for (DrawingTool tool : DrawingTool.values()) {
            String name = "tool." + tool.name().toLowerCase(java.util.Locale.ROOT);
            JMenuItem item = new ToolChoice(tool);
            UiText.tooltip(item, name);
            UiText.accessible(item, name);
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
        ink.add(UiText.item(name)).addActionListener(event -> page.setPenColor(color));
    }
}
