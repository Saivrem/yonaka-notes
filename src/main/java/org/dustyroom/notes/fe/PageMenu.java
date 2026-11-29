package org.dustyroom.notes.fe;

import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.fe.i18n.UiText;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.*;
import org.dustyroom.notes.be.models.Paper;

final class PageMenu extends JMenu {
    PageMenu(PageCanvas page, NotebookFiles files, Supplier<Path> chooseImage, Consumer<String> error) {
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
            JRadioButtonMenuItem item = UiText.radioItem("paper." + style.name().toLowerCase(java.util.Locale.ROOT));
            styles.put(style, item);
            group.add(item);
            paper.add(item);
            item.addActionListener(event -> {
                if (style == Paper.IMAGE) {
                    files.importPaper(chooseImage.get());
                } else {
                    files.changePaper(style);
                }
                styles.get(page.notebook().paper(page.notebook().currentIndex())).setSelected(true);
            });
        }
        JMenuItem adjust = add(UiText.item("page.adjust"));
        adjust.addActionListener(event -> files.adjustImage());
        JMenuItem apply = add(UiText.item("page.apply"));
        apply.addActionListener(event -> files.applyPaperToNotebook());
        addSeparator();
        add(UiText.item("page.clear")).addActionListener(event -> {
            try {
                page.clearInk();
            } catch (IllegalStateException failure) {
                error.accept(I18n.text("page.limit"));
            }
        });
        addSeparator();
        JMenuItem delete = add(UiText.item("page.delete"));
        delete.addActionListener(event -> files.deletePage(page.notebook().currentIndex()));
        Runnable sync = () -> {
            Paper active = page.notebook().paper(page.notebook().currentIndex());
            styles.get(active).setSelected(true);
            adjust.setEnabled(active == Paper.IMAGE);
            apply.setEnabled(active != Paper.IMAGE);
            delete.setEnabled(files.isEnabled() && page.notebook().pageCount() > 1);
            setEnabled(files.isEnabled());
        };
        page.addPropertyChangeListener("page", event -> sync.run());
        files.addPropertyChangeListener("enabled", event -> sync.run());
        sync.run();
    }
}
