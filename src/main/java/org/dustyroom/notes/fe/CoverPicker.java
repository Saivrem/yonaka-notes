package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.EnumMap;
import javax.swing.*;
import org.dustyroom.notes.be.models.NotebookCover;
import org.dustyroom.notes.fe.i18n.UiText;

final class CoverPicker extends JPanel {
    private final JLabel caption = new JLabel();
    private final ButtonGroup group = new ButtonGroup();
    private final EnumMap<NotebookCover, JToggleButton> buttons = new EnumMap<>(NotebookCover.class);

    CoverPicker(Runnable changed) {
        super(new BorderLayout());
        JPanel swatches = new JPanel(new FlowLayout(FlowLayout.LEADING, 3, 2));
        add(swatches, BorderLayout.CENTER);
        add(caption, BorderLayout.SOUTH);
        for (NotebookCover cover : NotebookCover.values()) {
            JToggleButton button = new JToggleButton(new HomePanel.Cover(cover.thumbnail(), 29, 39));
            String key = "cover." + cover.id();
            UiText.tooltip(button, key);
            UiText.accessible(button, key);
            button.setActionCommand(cover.id());
            button.addActionListener(event -> {
                UiText.text(caption, key);
                changed.run();
            });
            buttons.put(cover, button);
            group.add(button);
            swatches.add(button);
        }
        select(NotebookCover.PAGE);
    }

    NotebookCover selected() {
        return NotebookCover.fromId(group.getSelection().getActionCommand());
    }

    void select(NotebookCover cover) {
        buttons.get(cover).setSelected(true);
        UiText.text(caption, "cover." + cover.id());
    }

    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        for (JToggleButton button : buttons.values()) {
            button.setEnabled(enabled);
        }
    }
}
