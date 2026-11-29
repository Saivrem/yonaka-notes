package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.util.EnumMap;
import javax.swing.*;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.models.NotebookCover;
import org.dustyroom.notes.be.models.NotebookInfo;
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

    static NotebookInfo prompt(Component parent) {
        JPanel fields = new JPanel();
        fields.setLayout(new BoxLayout(fields, BoxLayout.Y_AXIS));
        JTextField title = new JTextField(28);
        JTextArea description = new JTextArea(4, 28);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        CoverPicker covers = new CoverPicker(() -> {});
        covers.select(NotebookCover.INDIGO);
        HomePanel.addField(fields, "home.name", title, title);
        HomePanel.addField(fields, "home.description", description, new JScrollPane(description));
        HomePanel.addField(fields, "cover.label", covers, covers);
        String[] options = {I18n.text("cover.create"), I18n.text("ui.cancel")};
        int result = JOptionPane.showOptionDialog(parent, fields, I18n.text("file.new"),
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
        return result == 0 ? new NotebookInfo(null, title.getText(), description.getText(), covers.selected()) : null;
    }
}
