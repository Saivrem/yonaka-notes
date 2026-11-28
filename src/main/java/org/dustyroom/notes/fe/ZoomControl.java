package org.dustyroom.notes.fe;

import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import javax.swing.*;

final class ZoomControl extends JPanel {
    ZoomControl(PageWorkspace workspace) {
        super(new FlowLayout(FlowLayout.TRAILING, 2, 4));
        JTextField percent = new JTextField(5);
        percent.setHorizontalAlignment(JTextField.TRAILING);
        percent.getAccessibleContext().setAccessibleName("Zoom percentage");
        percent.setToolTipText("Enter 1–1600% and press Return");
        add(percent);

        JButton modes = new JButton("▾");
        modes.getAccessibleContext().setAccessibleName("Zoom mode");
        modes.setToolTipText("Zoom mode");
        add(modes);
        JPopupMenu menu = new JPopupMenu();
        ButtonGroup choices = new ButtonGroup();
        JRadioButtonMenuItem window = new JRadioButtonMenuItem("Fit Window");
        JRadioButtonMenuItem width = new JRadioButtonMenuItem("Fit Width");
        JRadioButtonMenuItem manual = new JRadioButtonMenuItem("Custom…");
        for (JRadioButtonMenuItem item : new JRadioButtonMenuItem[]{window, width, manual}) {
            choices.add(item);
            menu.add(item);
        }
        window.addActionListener(event -> workspace.setZoom(PageWorkspace.Mode.FIT_WINDOW, workspace.percent()));
        width.addActionListener(event -> workspace.setZoom(PageWorkspace.Mode.FIT_WIDTH, workspace.percent()));
        manual.addActionListener(event -> {
            percent.requestFocusInWindow();
            percent.selectAll();
        });
        modes.addActionListener(event -> {
            switch (workspace.mode()) {
                case FIT_WINDOW -> window.setSelected(true);
                case FIT_WIDTH -> width.setSelected(true);
                case MANUAL -> manual.setSelected(true);
            }
            menu.show(modes, modes.getWidth() - menu.getPreferredSize().width, modes.getHeight());
        });

        Runnable refresh = () -> {
            long value = workspace.mode() == PageWorkspace.Mode.MANUAL
                    ? workspace.percent() : Math.round(workspace.displayScale() * 100);
            String formatted = "%d%%".formatted(value);
            if (!formatted.equals(percent.getText())) {
                percent.setText(formatted);
            }
        };
        percent.addActionListener(event -> {
            String value = percent.getText().strip();
            if (value.endsWith("%")) {
                value = value.substring(0, value.length() - 1).strip();
            }
            try {
                workspace.setZoom(PageWorkspace.Mode.MANUAL, Integer.parseInt(value));
            } catch (IllegalArgumentException invalid) {
                Toolkit.getDefaultToolkit().beep();
            }
            refresh.run();
            percent.selectAll();
        });
        percent.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent event) {
                percent.selectAll();
            }

            @Override
            public void focusLost(FocusEvent event) {
                refresh.run();
            }
        });
        workspace.addPropertyChangeListener("displayScale", event -> {
            if (!percent.isFocusOwner()) {
                refresh.run();
            }
        });
        workspace.addPropertyChangeListener("zoom", event -> refresh.run());
        refresh.run();
    }
}
