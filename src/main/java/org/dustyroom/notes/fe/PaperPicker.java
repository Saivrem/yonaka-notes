package org.dustyroom.notes.fe;

import java.awt.Dimension;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import javax.swing.*;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.fe.i18n.UiText;

final class PaperPicker extends JButton {
    PaperPicker(PageCanvas page, NotebookFiles files) {
        JPopupMenu menu = new JPopupMenu();
        ButtonGroup group = new ButtonGroup();
        EnumMap<Paper, JRadioButtonMenuItem> choices = new EnumMap<>(Paper.class);
        for (Paper paper : List.of(Paper.PLAIN, Paper.DOTS, Paper.RULED, Paper.GRID)) {
            JRadioButtonMenuItem item = UiText.radioItem(key(paper));
            item.addActionListener(event -> files.changePaper(paper));
            group.add(item);
            menu.add(item);
            choices.put(paper, item);
        }
        setComponentPopupMenu(menu);
        addActionListener(event -> menu.show(this, getWidth() - menu.getPreferredSize().width, getHeight()));
        Runnable refresh = () -> {
            Notebook notebook = page.notebook();
            int index = notebook.currentIndex();
            Paper paper = notebook.paper(index);
            if (paper == Paper.IMAGE) {
                group.clearSelection();
            } else {
                choices.get(paper).setSelected(true);
            }
            UiText.bind(this, "description", button -> {
                String label = I18n.text(paper == Paper.IMAGE ? "paper.imageName" : key(paper));
                button.setText(label + " ▾");
                String name = I18n.text("page.paper") + " — " + label;
                button.setToolTipText(name);
                button.getAccessibleContext().setAccessibleName(name);
            });
        };
        page.addPropertyChangeListener("page", event -> refresh.run());
        files.addPropertyChangeListener("enabled", event -> setEnabled(files.isEnabled()));
        refresh.run();
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension size = super.getPreferredSize();
        return new Dimension(size.width, EditorButton.TOOL_HEIGHT);
    }

    private static String key(Paper paper) {
        return "paper." + paper.name().toLowerCase(Locale.ROOT);
    }
}
