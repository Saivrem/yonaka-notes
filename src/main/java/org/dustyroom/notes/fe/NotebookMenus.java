package org.dustyroom.notes.fe;

import com.formdev.flatlaf.util.SystemInfo;
import java.awt.Desktop;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JRootPane;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.fe.i18n.UiText;

final class NotebookMenus {
    private final JMenuBar bar = new JMenuBar();
    private final NotebookFiles files;
    private final JMenu homeView = UiText.menu("menu.view");
    private final JMenu theme;
    private final JMenu help = UiText.menu("menu.help");
    private JMenu settingsMenu;
    private JMenuItem settings;
    private JPopupMenu.Separator settingsSeparator;
    private LookAndFeel homeLook = UIManager.getLookAndFeel();
    private LookAndFeel editorLook = homeLook;

    NotebookMenus(JRootPane root, Appearance appearance, NotebookFiles files) {
        this.files = files;
        theme = appearance.themeMenu();
        if (SystemInfo.isMacOS && SwingUtilities.getWindowAncestor(root) instanceof JFrame
                && Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_ABOUT)) {
            Desktop.getDesktop().setAboutHandler(event -> SwingUtilities.invokeLater(() -> NotebookWindow.showAbout(root)));
        } else {
            help.add(UiText.item("help.about")).addActionListener(event -> NotebookWindow.showAbout(root));
        }
        help.add(UiText.item("help.reportIssue")).addActionListener(event -> NotebookWindow.reportIssue(root));
        files.installReset(help, appearance, root);
        root.setJMenuBar(bar);
    }

    void installSettings(JFrame window, Appearance appearance) {
        if (SystemInfo.isMacOS && Desktop.isDesktopSupported()
                && Desktop.getDesktop().isSupported(Desktop.Action.APP_PREFERENCES)) {
            Desktop.getDesktop().setPreferencesHandler(event -> SwingUtilities.invokeLater(() -> appearance.choose(window)));
            return;
        }
        settingsMenu = UiText.menu("menu.edit");
        settingsSeparator = new JPopupMenu.Separator();
        settings = UiText.item("ui.settings");
        settings.setName("settings");
        settings.addActionListener(event -> appearance.choose(window));
    }

    void showHome() {
        // Reinsert in display order because the macOS screen menu appends newly visible menus.
        bar.removeAll();
        bar.add(files);
        if (settings != null) {
            settingsMenu.add(settings);
            bar.add(settingsMenu);
        }
        homeView.add(theme);
        bar.add(homeView);
        bar.add(help);
        homeLook = refreshLook(homeLook);
        bar.revalidate();
        bar.repaint();
    }

    void showEditor(NotebookEditor editor) {
        bar.removeAll();
        bar.add(files);
        if (settings != null) {
            editor.edit.add(settingsSeparator);
            editor.edit.add(settings);
        }
        bar.add(editor.edit);
        editor.view.add(theme);
        bar.add(editor.view);
        bar.add(editor.pageMenu);
        bar.add(help);
        editorLook = refreshLook(editorLook);
        bar.revalidate();
        bar.repaint();
    }

    private LookAndFeel refreshLook(LookAndFeel previous) {
        // A detached screen menu can miss a live theme change on the other screen.
        LookAndFeel current = UIManager.getLookAndFeel();
        if (previous != current) {
            SwingUtilities.updateComponentTreeUI(bar);
        }
        return current;
    }
}
