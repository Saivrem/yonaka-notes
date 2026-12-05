package org.dustyroom.notes.fe;

import org.dustyroom.notes.fe.i18n.UiText;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.event.FocusListener;
import java.awt.event.FocusEvent;
import javax.swing.*;

final class ZoomControl extends JPanel implements FocusListener {
    private final PageWorkspace workspace;
    private final JTextField percent = new JTextField(5);

    ZoomControl(PageWorkspace workspace) {
        super(new FlowLayout(FlowLayout.LEADING, 4, 0));
        this.workspace = workspace;
        percent.setPreferredSize(new Dimension(percent.getPreferredSize().width, EditorButton.TOOL_HEIGHT));
        percent.setHorizontalAlignment(JTextField.TRAILING);
        UiText.accessible(percent, "zoom.percent");
        UiText.tooltip(percent, "zoom.tip");
        add(percent);

        JButton modes = new JButton("▾");
        EditorButton.size(modes, 34);
        UiText.accessible(modes, "zoom.mode");
        UiText.tooltip(modes, "zoom.mode");
        add(modes);
        JPopupMenu menu = new JPopupMenu();
        ButtonGroup choices = new ButtonGroup();
        JRadioButtonMenuItem window = UiText.radioItem("zoom.window");
        JRadioButtonMenuItem width = UiText.radioItem("zoom.width");
        JRadioButtonMenuItem manual = UiText.radioItem("zoom.custom");
        for (JRadioButtonMenuItem item : new JRadioButtonMenuItem[]{window, width, manual}) {
            choices.add(item);
            menu.add(item);
        }
        window.addActionListener(event -> workspace.setZoom(ZoomMode.FIT_WINDOW, workspace.getPercent()));
        width.addActionListener(event -> workspace.setZoom(ZoomMode.FIT_WIDTH, workspace.getPercent()));
        manual.addActionListener(event -> {
            percent.requestFocusInWindow();
            percent.selectAll();
        });
        modes.addActionListener(event -> {
            switch (workspace.getMode()) {
                case FIT_WINDOW -> window.setSelected(true);
                case FIT_WIDTH -> width.setSelected(true);
                case MANUAL -> manual.setSelected(true);
            }
            menu.show(modes, modes.getWidth() - menu.getPreferredSize().width, modes.getHeight());
        });

        percent.addActionListener(event -> {
            String value = percent.getText().strip();
            if (value.endsWith("%")) {
                value = value.substring(0, value.length() - 1).strip();
            }
            try {
                workspace.setZoom(ZoomMode.MANUAL, Integer.parseInt(value));
            } catch (IllegalArgumentException invalid) {
                Toolkit.getDefaultToolkit().beep();
            }
            refresh();
            percent.selectAll();
        });
        percent.addFocusListener(this);
        workspace.addPropertyChangeListener("displayScale", event -> {
            if (!percent.isFocusOwner()) {
                refresh();
            }
        });
        workspace.addPropertyChangeListener("zoom", event -> refresh());
        refresh();
    }

    @Override
    public void focusGained(FocusEvent event) {
        percent.selectAll();
    }

    @Override
    public void focusLost(FocusEvent event) {
        refresh();
    }

    private void refresh() {
        long value = workspace.getMode() == ZoomMode.MANUAL
                ? workspace.getPercent() : Math.round(workspace.displayScale() * 100);
        String formatted = "%d%%".formatted(value);
        if (!formatted.equals(percent.getText())) {
            percent.setText(formatted);
        }
    }
}
