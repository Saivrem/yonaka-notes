package org.dustyroom.notes.fe;

import org.dustyroom.notes.fe.i18n.UiText;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.function.Supplier;
import javax.swing.*;
import org.dustyroom.notes.be.models.Paper;

final class PageMenu extends JMenu {
    PageMenu(PageCanvas page, NotebookFiles files, Supplier<Path> chooseImage) {
        UiText.text(this, "menu.page");
        add(UiText.item("page.append")).addActionListener(event -> files.appendPage());
        add(UiText.item("page.size")).addActionListener(event -> files.appendSizedPage(SheetSizeDialog.choose(page)));
        add(UiText.item("page.image")).addActionListener(event -> files.appendImage(chooseImage.get()));
        add(UiText.item("page.same")).addActionListener(event -> files.appendPage(true));
        addSeparator();
        JMenu paper = UiText.menu("page.paper");
        add(paper);
        EnumMap<Paper, JRadioButtonMenuItem> styles = new EnumMap<>(Paper.class);
        ButtonGroup group = new ButtonGroup();
        for (Paper style : Paper.values()) {
            JRadioButtonMenuItem item = UiText.radioItem(PaperPicker.key(style));
            styles.put(style, item);
            group.add(item);
            paper.add(item);
            item.addActionListener(event -> {
                if (style == Paper.IMAGE) {
                    files.importPaper(chooseImage.get());
                } else {
                    files.changePaper(style);
                }
                if (files.isEnabled()) {
                    styles.get(page.getNotebook().paper(page.getNotebook().currentIndex())).setSelected(true);
                }
            });
        }
        paper.add(PaperPicker.worksheets(files));
        JMenuItem adjust = add(UiText.item("page.adjust"));
        adjust.addActionListener(event -> files.adjustImage());
        JMenuItem apply = add(UiText.item("page.apply"));
        apply.addActionListener(event -> files.applyPaperToNotebook());
        addSeparator();
        add(UiText.item("page.clear")).addActionListener(event -> page.clearInk());
        addSeparator();
        JMenuItem delete = add(UiText.item("page.delete"));
        delete.addActionListener(event -> files.deletePage(page.getNotebook().currentIndex()));
        Runnable sync = () -> {
            Paper active = page.getNotebook().paper(page.getNotebook().currentIndex());
            styles.get(active).setSelected(true);
            adjust.setEnabled(active == Paper.IMAGE);
            apply.setEnabled(active != Paper.IMAGE);
            delete.setEnabled(files.isEnabled() && page.getNotebook().pageCount() > 1);
            setEnabled(files.isEnabled());
        };
        page.addPropertyChangeListener("page", event -> sync.run());
        files.addPropertyChangeListener("enabled", event -> sync.run());
        sync.run();
    }
}
