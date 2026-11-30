package org.dustyroom.notes.fe;

import java.awt.Dimension;
import org.dustyroom.notes.be.persistence.BackgroundLibrary.Entry;
import java.util.concurrent.ExecutionException;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import org.dustyroom.notes.be.persistence.BackgroundLibrary;
import org.dustyroom.notes.be.persistence.PaperStore;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import javax.swing.*;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.Worksheet;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.fe.i18n.UiText;

final class PaperPicker extends JButton {
    PaperPicker(PageCanvas page, NotebookFiles files) {
        this(page, files, new BackgroundLibrary(PaperStore.localDatabase().resolveSibling("backgrounds")));
    }

    PaperPicker(PageCanvas page, NotebookFiles files, BackgroundLibrary library) {
        putClientProperty("html.disable", true);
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
        menu.addSeparator();
        menu.add(worksheets(files));
        JMenu user = UiText.menu("paper.library");
        menu.add(user);
        JMenuItem add = UiText.item("paper.import");
        add.addActionListener(event -> files.importBackground(library, NotebookFiles.chooseImage(this)));
        menu.add(add);
        menu.add(UiText.item("paper.manage")).addActionListener(event -> BackgroundManager.open(this, library));
        user.add(UiText.item("paper.loading")).setEnabled(false);
        user.getPopupMenu().addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent event) {
                loadBackgrounds(user, library, files);
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent event) {}

            @Override
            public void popupMenuCanceled(PopupMenuEvent event) {}
        });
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
            String paperName = notebook.paperName(index);
            UiText.bind(this, "description", button -> {
                String label = I18n.text(paper == Paper.IMAGE ? "paper.imageName" : key(paper));
                if (paper == Paper.IMAGE && paperName != null) {
                    label = paperName;
                }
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

    private static JMenu templates(String key, NotebookFiles files, String... names) {
        JMenu menu = UiText.menu(key);
        for (String name : names) {
            JMenuItem item = UiText.item("template." + name);
            item.addActionListener(event -> files.useWorksheet(new Worksheet(name + ".png", item.getText())));
            menu.add(item);
        }
        return menu;
    }

    static JMenu worksheets(NotebookFiles files) {
        JMenu menu = UiText.menu("worksheet.menu");
        JMenu languages = UiText.menu("worksheet.languages");
        languages.add(kana("worksheet.hiragana", Worksheet.HIRAGANA, files));
        languages.add(kana("worksheet.katakana", Worksheet.KATAKANA, files));
        JMenu kanji = UiText.menu("worksheet.kanji");
        kanji.add(UiText.item("worksheet.grid")).addActionListener(event -> files.useWorksheet(Worksheet.KANJI));
        kanji.add(UiText.item("worksheet.export")).addActionListener(event -> files.exportTemplate(NotebookFiles.chooseTemplate(files)));
        languages.add(kanji);
        menu.add(languages);
        menu.add(templates("worksheet.music", files, "manuscript", "tablature"));
        menu.add(templates("worksheet.other", files, "isometric", "cornell"));
        return menu;
    }

    private static JMenu kana(String key, List<Worksheet> sheets, NotebookFiles files) {
        JMenu menu = UiText.menu(key);
        for (Worksheet sheet : sheets) {
            menu.add(new JMenuItem(sheet.label())).addActionListener(event -> files.useWorksheet(sheet));
        }
        return menu;
    }

    private static void loadBackgrounds(JMenu menu, BackgroundLibrary library, NotebookFiles files) {
        menu.removeAll();
        menu.add(UiText.item("paper.loading")).setEnabled(false);
        new SwingWorker<List<Entry>, Void>() {
            @Override
            protected List<Entry> doInBackground() throws Exception {
                return library.entries();
            }

            @Override
            protected void done() {
                try {
                    List<Entry> entries = get();
                    menu.removeAll();
                    for (Entry entry : entries) {
                        JMenuItem item = new JMenuItem();
                        item.putClientProperty("html.disable", true);
                        item.setText(entry.title());
                        item.addActionListener(event -> files.useBackground(entry));
                        menu.add(item);
                    }
                    if (entries.isEmpty()) {
                        menu.add(UiText.item("paper.empty")).setEnabled(false);
                    }
                } catch (ExecutionException failure) {
                    menu.removeAll();
                    menu.add(UiText.item("paper.unavailable")).setEnabled(false);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
                menu.getPopupMenu().pack();
            }
        }.execute();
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
