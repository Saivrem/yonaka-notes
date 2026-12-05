package org.dustyroom.notes.fe;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatPropertiesLaf;
import com.formdev.flatlaf.util.SystemInfo;
import java.awt.*;
import java.nio.file.Path;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.i18n.TranslationFiles;
import org.dustyroom.notes.be.models.i18n.Language;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.fe.i18n.UiText;
import org.dustyroom.notes.fe.settings.TranslationPanel;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.Properties;
import java.util.concurrent.Executors;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;
import java.util.prefs.BackingStoreException;
import org.dustyroom.notes.be.persistence.LocalSettings;
import javax.swing.*;

public final class Appearance {
    final NotebookProfile profile;
    private final Preferences settings;
    private final BooleanSupplier detectSystemDark;
    private final EnumMap<ThemeMode, JRadioButtonMenuItem> choices = new EnumMap<>(ThemeMode.class);
    private volatile ThemeMode mode;
    private Boolean dark;
    private boolean choosing;
    Runnable folderChanged = () -> {};
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("system-appearance").factory());

    public Appearance() {
        this(localProfile(), Appearance::systemDark);
    }

    private static NotebookProfile localProfile() {
        return new NotebookProfile(PaperStore.localDatabase(), Preferences.userNodeForPackage(Appearance.class));
    }

    Appearance(NotebookProfile profile, BooleanSupplier detectSystemDark) {
        this.profile = profile;
        this.settings = profile.getPreferences();
        this.detectSystemDark = detectSystemDark;
        mode = ThemeMode.valueOf(settings.get("theme", ThemeMode.System.name()));
    }

    void start() {
        apply(mode == ThemeMode.Dark);
        UiText.installDefaults();
        worker.scheduleWithFixedDelay(this::checkSystemTheme, 0, 5, TimeUnit.SECONDS);
    }

    private void checkSystemTheme() {
        if (mode == ThemeMode.System) {
            boolean detected = detectSystemDark.getAsBoolean();
            SwingUtilities.invokeLater(() -> {
                if (mode == ThemeMode.System && !worker.isShutdown()) {
                    apply(detected);
                }
            });
        }
    }

    JMenu themeMenu() {
        JMenu menu = UiText.menu("settings.theme");
        ButtonGroup group = new ButtonGroup();
        for (ThemeMode option : ThemeMode.values()) {
            JRadioButtonMenuItem item = UiText.radioItem("theme." + option.name().toLowerCase(Locale.ROOT));
            choices.put(option, item);
            group.add(item);
            menu.add(item);
            item.setSelected(option == mode);
            item.addActionListener(event -> selectMode(option));
        }
        return menu;
    }

    private void selectMode(ThemeMode selected) {
        if (mode == selected) {
            return;
        }
        mode = selected;
        settings.put("theme", selected.name());
        JRadioButtonMenuItem item = choices.get(selected);
        if (item != null) {
            item.setSelected(true);
        }
        if (selected == ThemeMode.System) {
            worker.execute(this::checkSystemTheme);
        } else {
            apply(selected == ThemeMode.Dark);
        }
    }

    private static boolean systemDark() {
        String[] command;
        if (SystemInfo.isMacOS) {
            command = new String[]{"defaults", "read", "-g", "AppleInterfaceStyle"};
        } else if (SystemInfo.isWindows) {
            command = new String[]{"reg", "query", "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                    "/v", "AppsUseLightTheme"};
        } else {
            command = new String[]{"gsettings", "get", "org.gnome.desktop.interface", "color-scheme"};
        }
        Process probe = null;
        try {
            probe = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            if (probe.waitFor(2, TimeUnit.SECONDS) && probe.exitValue() == 0) {
                try (InputStream input = probe.getInputStream()) {
                    String result = new String(input.readAllBytes(), StandardCharsets.UTF_8).strip().toLowerCase(Locale.ROOT);
                    return SystemInfo.isWindows ? result.endsWith("0x0") : result.contains("dark");
                }
            }
        } catch (IOException ignored) {
            // Use the light palette when the desktop does not expose a color scheme.
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } finally {
            if (probe != null && probe.isAlive()) {
                probe.destroyForcibly();
            }
        }
        return false;
    }

    public static void loadLanguage() {
        NotebookProfile profile = localProfile();
        String selected = profile.getPreferences().get("language", "en-US");
        I18n.loadProfile(new TranslationFiles(profile.getDirectory()).load(), selected);
    }

    void clearLocalSettings() throws IOException, BackingStoreException {
        LocalSettings.reset(profile.getDatabase(), settings);
    }

    void applyDefaults() {
        mode = ThemeMode.System;
        JRadioButtonMenuItem system = choices.get(mode);
        if (system != null) {
            system.setSelected(true);
        }
        worker.execute(this::checkSystemTheme);
        I18n.select("en-US");
        UiText.refresh();
        folderChanged.run();
    }

    void choose(Window parent) {
        if (choosing) {
            return;
        }
        choosing = true;
        CompletableFuture.supplyAsync(NotebookFolder::defaultFolder).whenCompleteAsync((folder, failure) -> {
            try {
                if (parent.isDisplayable() && !worker.isShutdown()) {
                    if (failure == null) {
                        choose(parent, folder);
                    } else {
                        JOptionPane.showMessageDialog(parent, I18n.text("settings.unavailable"));
                    }
                }
            } finally {
                choosing = false;
            }
        }, SwingUtilities::invokeLater);
    }

    private void choose(Window parent, Path defaultFolder) {
        DefaultComboBoxModel<Language> languages = new DefaultComboBoxModel<>(I18n.languages().toArray(Language[]::new));
        languages.setSelectedItem(I18n.language());
        JComboBox<Language> language = new JComboBox<>(languages);
        JComboBox<String> themes = UiText.combo("theme.system", "theme.light", "theme.dark");
        themes.setSelectedIndex(mode.ordinal());
        JPanel appearance = new JPanel(new GridLayout(0, 1, 0, 6));
        JLabel themeLabel = UiText.label("settings.theme");
        themeLabel.setLabelFor(themes);
        appearance.add(themeLabel);
        appearance.add(themes);
        JLabel languageLabel = UiText.label("ui.language");
        languageLabel.setLabelFor(language);
        appearance.add(languageLabel);
        appearance.add(language);
        JPanel appearancePage = new JPanel(new BorderLayout());
        appearancePage.add(appearance, BorderLayout.NORTH);
        JTextField folder = new JTextField(settings.get("notebookFolder", defaultFolder.toString()));
        folder.setEditable(false);
        JLabel folderLabel = UiText.label("settings.folder");
        folderLabel.setLabelFor(folder);
        JButton browse = UiText.button("settings.browse");
        browse.addActionListener(event -> {
            JFileChooser chooser = new JFileChooser(folder.getText());
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) {
                folder.setText(chooser.getSelectedFile().getAbsolutePath());
            }
        });
        JButton reset = UiText.button("settings.defaultFolder");
        reset.addActionListener(event -> folder.setText(defaultFolder.toString()));
        JPanel buttonsFolder = new JPanel(new FlowLayout(FlowLayout.LEADING));
        buttonsFolder.add(browse);
        buttonsFolder.add(reset);
        JPanel folderPage = new JPanel(new BorderLayout(0, 6));
        folderPage.add(folderLabel, BorderLayout.NORTH);
        folderPage.add(folder, BorderLayout.CENTER);
        folderPage.add(buttonsFolder, BorderLayout.SOUTH);
        JPanel notebooks = new JPanel(new BorderLayout());
        notebooks.add(folderPage, BorderLayout.NORTH);
        String[] sections = {"ui.appearance", "translations.title", "settings.notebooks"};
        CardLayout layout = new CardLayout();
        JPanel pages = new JPanel(layout);
        pages.add(appearancePage, sections[0]);
        pages.add(new TranslationPanel(profile.getDirectory(), languages), sections[1]);
        pages.add(notebooks, sections[2]);
        JList<String> sidebar = new JList<>(sections);
        sidebar.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        sidebar.setFixedCellHeight(36);
        sidebar.setFixedCellWidth(165);
        sidebar.setCellRenderer(new org.dustyroom.notes.fe.i18n.TranslationRenderer());
        UiText.accessible(sidebar, "settings.sections");
        sidebar.addListSelectionListener(event -> {
            if (sidebar.getSelectedValue() != null) {
                layout.show(pages, sidebar.getSelectedValue());
            }
        });
        sidebar.setSelectedIndex(0);

        JDialog dialog = new JDialog(parent, Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        UiText.bind(dialog, "title", target -> target.setTitle(I18n.text("ui.settings_label")));
        JButton cancel = UiText.button("ui.cancel");
        JButton apply = UiText.button("ui.apply");
        JButton ok = UiText.button("swing.OptionPane.okButtonText");
        Runnable save = () -> {
            String previousFolder = settings.get("notebookFolder", defaultFolder.toString());
            if (!previousFolder.equals(folder.getText())) {
                if (defaultFolder.toString().equals(folder.getText())) {
                    settings.remove("notebookFolder");
                } else {
                    settings.put("notebookFolder", folder.getText());
                }
                folderChanged.run();
            }
            selectMode(ThemeMode.values()[themes.getSelectedIndex()]);
            Language selected = (Language) languages.getSelectedItem();
            if (!selected.getId().equals(I18n.language().getId())) {
                I18n.select(selected.getId());
                settings.put("language", selected.getId());
                UiText.refresh();
            }
        };
        cancel.addActionListener(event -> dialog.dispose());
        apply.addActionListener(event -> save.run());
        ok.addActionListener(event -> {
            save.run();
            dialog.dispose();
        });
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 0));
        buttons.add(cancel);
        buttons.add(apply);
        buttons.add(ok);
        JPanel body = new JPanel(new BorderLayout(16, 18));
        body.setBorder(BorderFactory.createEmptyBorder(16, 16, 12, 16));
        body.add(sidebar, BorderLayout.WEST);
        body.add(pages, BorderLayout.CENTER);
        body.add(buttons, BorderLayout.SOUTH);
        dialog.setContentPane(body);
        dialog.getRootPane().setDefaultButton(ok);
        dialog.getRootPane().registerKeyboardAction(event -> dialog.dispose(),
                KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.pack();
        dialog.setMinimumSize(dialog.getSize());
        dialog.setSize(Math.max(740, dialog.getWidth()), Math.max(440, dialog.getHeight()));
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    void close() {
        worker.shutdownNow();
    }

    private void apply(boolean useDark) {
        if (Boolean.valueOf(useDark).equals(dark)) {
            return;
        }
        String name = useDark ? "ayu-dark" : "ayu-light";
        Properties palette = new Properties();
        try (InputStream input = Appearance.class.getResourceAsStream(name + ".properties")) {
            palette.load(input);
            UIManager.setLookAndFeel(new FlatPropertiesLaf(name, palette));
        } catch (IOException | UnsupportedLookAndFeelException failure) {
            throw new IllegalStateException("Could not load " + name, failure);
        }
        dark = useDark;
        FlatLaf.updateUI();
    }
}
