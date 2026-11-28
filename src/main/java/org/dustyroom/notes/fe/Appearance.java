package org.dustyroom.notes.fe;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatPropertiesLaf;
import com.formdev.flatlaf.util.SystemInfo;
import java.awt.Window;
import java.awt.GridLayout;
import java.nio.file.Path;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.i18n.TranslationFiles;
import org.dustyroom.notes.be.models.i18n.Language;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.fe.i18n.UiText;
import org.dustyroom.notes.fe.settings.TranslationPanel;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;
import javax.swing.*;

public final class Appearance {
    enum Mode { System, Light, Dark }
    private final Preferences settings = Preferences.userNodeForPackage(Appearance.class);
    private volatile Mode mode = Mode.valueOf(settings.get("theme", Mode.System.name()));
    private Boolean dark;
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("system-appearance").factory());

    void start() {
        apply(mode == Mode.Dark);
        UiText.installDefaults();
        worker.scheduleWithFixedDelay(() -> {
            if (mode == Mode.System) {
                boolean detected = systemDark();
                SwingUtilities.invokeLater(() -> {
                    if (mode == Mode.System) {
                        apply(detected);
                    }
                });
            }
        }, 0, 5, TimeUnit.SECONDS);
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

    private static Path profile() {
        return PaperStore.localDatabase().getParent();
    }

    public static void loadLanguage() {
        String selected = Preferences.userNodeForPackage(Appearance.class).get("language", "en-US");
        I18n.loadProfile(new TranslationFiles(profile()).load(), selected);
    }

    void choose(Window parent) {
        DefaultComboBoxModel<Language> languages = new DefaultComboBoxModel<>(I18n.languages().toArray(Language[]::new));
        languages.setSelectedItem(I18n.language());
        JComboBox<Language> language = new JComboBox<>(languages);
        JComboBox<String> themes = UiText.combo("theme.system", "theme.light", "theme.dark");
        themes.setSelectedIndex(mode.ordinal());
        JPanel appearance = new JPanel(new GridLayout(0, 2, 12, 12));
        JLabel themeLabel = UiText.label("ui.appearance");
        themeLabel.setLabelFor(themes);
        appearance.add(themeLabel);
        appearance.add(themes);
        JLabel languageLabel = UiText.label("ui.language");
        languageLabel.setLabelFor(language);
        appearance.add(languageLabel);
        appearance.add(language);
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab(I18n.text("ui.appearance"), appearance);
        tabs.addTab(I18n.text("translations.title"), new TranslationPanel(profile(), languages));
        UiText.bind(tabs, "titles", target -> {
            target.setTitleAt(0, I18n.text("ui.appearance"));
            target.setTitleAt(1, I18n.text("translations.title"));
        });
        while (true) {
            String[] buttons = {I18n.text("swing.OptionPane.okButtonText"), I18n.text("ui.apply"), I18n.text("ui.cancel")};
            int choice = JOptionPane.showOptionDialog(parent, tabs, I18n.text("ui.settings_label"),
                    JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, buttons, buttons[0]);
            if (choice != 0 && choice != 1) {
                return;
            }
            mode = Mode.values()[themes.getSelectedIndex()];
            settings.put("theme", mode.name());
            Language selected = (Language) languages.getSelectedItem();
            I18n.select(selected.id());
            settings.put("language", selected.id());
            if (mode != Mode.System) {
                apply(mode == Mode.Dark);
            }
            UiText.refresh();
            if (choice == 0) {
                return;
            }
        }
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
