package org.dustyroom.notes.fe;

import org.dustyroom.notes.fe.i18n.UiText;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.event.FocusListener;
import java.awt.event.FocusEvent;
import javax.swing.*;

final class ZoomControl extends JPanel implements FocusListener {
    private final PageWorkspace workspace;
    private final JTextField percent = new JTextField(5);

    ZoomControl(PageWorkspace workspace) {
        super(new FlowLayout(FlowLayout.CENTER, 0, 0));
        this.workspace = workspace;
        percent.setHorizontalAlignment(JTextField.CENTER);
        UiText.accessible(percent, "zoom.percent");
        UiText.tooltip(percent, "zoom.tip");
        add(percent);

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
