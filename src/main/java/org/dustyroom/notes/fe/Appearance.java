package org.dustyroom.notes.fe;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatPropertiesLaf;
import com.formdev.flatlaf.util.SystemInfo;
import java.awt.Window;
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

final class Appearance {
    enum Mode { System, Light, Dark }
    private final Preferences settings = Preferences.userNodeForPackage(Appearance.class);
    private volatile Mode mode = Mode.valueOf(settings.get("theme", Mode.System.name()));
    private Boolean dark;
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("system-appearance").factory());

    void start() {
        apply(mode == Mode.Dark);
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

    void choose(Window parent) {
        Mode selected = (Mode) JOptionPane.showInputDialog(parent, "Appearance", "Settings",
                JOptionPane.PLAIN_MESSAGE, null, Mode.values(), mode);
        if (selected != null) {
            mode = selected;
            settings.put("theme", selected.name());
            if (mode != Mode.System) {
                apply(mode == Mode.Dark);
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
