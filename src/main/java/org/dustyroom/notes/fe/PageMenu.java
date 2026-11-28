package org.dustyroom.notes.fe;

import java.nio.file.Path;
import java.util.EnumMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.*;
import org.dustyroom.notes.be.models.Paper;

final class PageMenu extends JMenu {
    PageMenu(PageCanvas page, NotebookFiles files, Supplier<Path> chooseImage, Consumer<String> error) {
        super("Page");
        add("Append page").addActionListener(event -> files.appendPage());
        add("Новая страница по размеру…").addActionListener(event -> files.appendSizedPage(SheetSizeDialog.choose(page)));
        add("Новая страница из изображения…").addActionListener(event -> files.appendImage(chooseImage.get()));
        add("Новая страница с такой же подложкой").addActionListener(event -> files.appendPage(true));
        addSeparator();
        JMenu paper = new JMenu("Paper");
        add(paper);
        EnumMap<Paper, JRadioButtonMenuItem> styles = new EnumMap<>(Paper.class);
        ButtonGroup group = new ButtonGroup();
        for (Paper style : Paper.values()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(style.toString());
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
        JMenuItem adjust = add("Adjust Image…");
        adjust.addActionListener(event -> files.adjustImage());
        JMenuItem apply = add("Apply to notebook");
        apply.addActionListener(event -> files.applyPaperToNotebook());
        addSeparator();
        add("Clear page ink").addActionListener(event -> {
            try {
                page.clearInk();
            } catch (IllegalStateException failure) {
                error.accept(failure.getMessage());
            }
        });
        Runnable sync = () -> {
            Paper active = page.notebook().paper(page.notebook().currentIndex());
            styles.get(active).setSelected(true);
            adjust.setEnabled(active == Paper.IMAGE);
            apply.setEnabled(active != Paper.IMAGE);
            setEnabled(files.isEnabled());
        };
        page.addPropertyChangeListener("page", event -> sync.run());
        files.addPropertyChangeListener("enabled", event -> sync.run());
        sync.run();
    }
}
