package org.dustyroom.notes.fe;

import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.fe.i18n.UiText;
import java.awt.*;
import java.util.EnumMap;
import java.util.Locale;
import javax.swing.*;
import org.dustyroom.notes.be.models.DrawingTool;

final class PenToolbar extends JPanel {
    final JMenu ink = UiText.menu("ink.menu");
    final JMenuItem select = UiText.item("ink.select");

    private static String key(DrawingTool tool) {
        return "tool." + tool.name().toLowerCase(Locale.ROOT);
    }

    PenToolbar(PageCanvas page, NotebookFiles files, PageWorkspace workspace, Runnable home) {
        super(new BorderLayout());
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 3));
        add(tools, BorderLayout.WEST);
        JButton back = button(ToolbarIcon.HOME, "home.back");
        back.addActionListener(event -> files.goHome(home));
        JButton save = button(ToolbarIcon.SAVE, "file.save");
        save.addActionListener(event -> files.requestSave());
        Runnable updateFiles = () -> {
            back.setEnabled(files.isEnabled());
            save.setEnabled(files.isEnabled() && page.isEnabled());
        };
        files.addPropertyChangeListener("enabled", event -> updateFiles.run());
        page.addPropertyChangeListener("enabled", event -> updateFiles.run());
        updateFiles.run();
        tools.add(back);
        tools.add(save);
        tools.add(divider());
        JButton picker = new JButton("▾");
        EditorButton.size(picker, 48);
        tools.add(picker);
        JPopupMenu menu = new JPopupMenu();
        picker.setComponentPopupMenu(menu);
        picker.addActionListener(event -> menu.show(picker, 0, picker.getHeight()));

        WidthSlider width = new WidthSlider(page);
        tools.add(width);
        JButton color = new JButton();
        EditorButton.size(color, 48);
        tools.add(color);
        Runnable chooseColor = () -> {
            Color selected = InkColorPanel.choose(this, page.penColor());
            if (selected != null) {
                page.setPenColor(selected);
            }
        };
        color.addActionListener(event -> chooseColor.run());

        JToggleButton selection = new JToggleButton(ToolIcon.SELECTION);
        selection.setRequestFocusEnabled(false);
        EditorButton.size(selection, EditorButton.TOOL_HEIGHT);
        UiText.accessible(selection, "ink.selectMove");
        UiText.tooltip(selection, "ink.selectMove");
        tools.add(selection);

        JButton clear = new JButton(new ClearInkIcon());
        clear.setRequestFocusEnabled(false);
        EditorButton.size(clear, 48);
        UiText.tooltip(clear, "page.clear");
        UiText.accessible(clear, "page.clear");
        clear.addActionListener(event -> page.clearInk());
        tools.add(clear);
        tools.add(divider());
        JPanel navigation = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
        navigation.add(EditorButton.history(page.undo, false));
        navigation.add(EditorButton.history(page.redo, true));
        navigation.add(divider());
        navigation.add(fit(workspace, ZoomMode.FIT_WIDTH, ToolbarIcon.WIDTH, "zoom.width"));
        navigation.add(fit(workspace, ZoomMode.FIT_HEIGHT, ToolbarIcon.HEIGHT, "zoom.height"));
        navigation.add(fit(workspace, ZoomMode.FIT_WINDOW, ToolbarIcon.WINDOW, "zoom.window"));
        tools.add(navigation);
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
        ink.add(UiText.item("ink.custom")).addActionListener(event -> chooseColor.run());
        ink.add(UiText.item("ink.opacity")).addActionListener(event -> {
            JSpinner value = new JSpinner(new SpinnerNumberModel(page.opacity(), 0, page.getTool().getMaximumOpacity(), 1));
            if (JOptionPane.showConfirmDialog(this, value, I18n.text("ink.percent"), JOptionPane.OK_CANCEL_OPTION)
                    == JOptionPane.OK_OPTION) {
                page.setOpacity((int) value.getValue());
            }
        });

        EnumMap<DrawingTool, JMenuItem> choices = new EnumMap<>(DrawingTool.class);
        Runnable refresh = () -> {
            DrawingTool tool = page.getTool();
            boolean selecting = page.isSelecting();
            selection.setSelected(selecting);
            picker.setIcon(new ToolIcon(tool));
            String toolKey = key(tool);
            UiText.bind(picker, "description", button -> {
                String text = I18n.text("ink.tool", I18n.text(toolKey));
                button.setToolTipText(text);
                button.getAccessibleContext().setAccessibleName(text);
            });
            width.setEnabled(!page.isSelecting() && page.isEnabled());
            width.repaint();
            ink.setEnabled(width.isEnabled() && files.isEnabled() && tool != DrawingTool.ERASER);
            color.setEnabled(ink.isEnabled());
            Color current = page.penColor();
            color.setIcon(new InkSwatch(current));
            String hex = "#%06X".formatted(current.getRGB() & 0xffffff);
            UiText.tooltip(color, "ink.currentColor", hex);
            UiText.bind(color, "accessible", button ->
                    button.getAccessibleContext().setAccessibleName(I18n.text("ink.currentColor", hex)));
            select.setEnabled(page.isEnabled());
            selection.setEnabled(select.isEnabled());
            picker.setEnabled(page.isEnabled());
            choices.forEach((choice, item) -> item.setSelected(!page.isSelecting() && choice == tool));
        };
        for (DrawingTool tool : DrawingTool.values()) {
            String name = key(tool);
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
        selection.addActionListener(event -> {
            if (page.isSelecting()) {
                page.selectTool(page.getTool());
                refresh.run();
            } else {
                select.doClick(0);
            }
        });
        files.addPropertyChangeListener("enabled", event -> refresh.run());
        page.addPropertyChangeListener("penColor", event -> refresh.run());
        page.addPropertyChangeListener("enabled", event -> refresh.run());
        refresh.run();
    }

    private static JSeparator divider() {
        JSeparator divider = new JSeparator(SwingConstants.VERTICAL);
        divider.setPreferredSize(new Dimension(1, 24));
        return divider;
    }

    private static JButton button(ToolbarIcon icon, String key) {
        JButton button = new JButton(icon);
        EditorButton.size(button, EditorButton.TOOL_HEIGHT);
        UiText.tooltip(button, key);
        UiText.accessible(button, key);
        return button;
    }

    private static JToggleButton fit(PageWorkspace workspace, ZoomMode mode, ToolbarIcon icon, String key) {
        JToggleButton button = new JToggleButton(icon);
        EditorButton.size(button, EditorButton.TOOL_HEIGHT);
        UiText.tooltip(button, key);
        UiText.accessible(button, key);
        button.setSelected(workspace.getMode() == mode);
        button.addActionListener(event -> workspace.setZoom(mode, workspace.getPercent()));
        workspace.addPropertyChangeListener("zoom", event -> button.setSelected(workspace.getMode() == mode));
        return button;
    }

    private void addColor(PageCanvas page, String name, Color color) {
        ink.add(UiText.item(name)).addActionListener(event -> page.setPenColor(color));
    }
}
