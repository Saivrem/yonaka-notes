package org.dustyroom.notes.fe;

import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.fe.i18n.UiText;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.SwingUtilities;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.WindowConstants;
import org.dustyroom.notes.be.services.NotebookFactory;

public final class NotebookWindow {
    private NotebookWindow() {
    }

    static int menuShortcutMask() {
        return GraphicsEnvironment.isHeadless() ? InputEvent.CTRL_DOWN_MASK
                : Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
    }

    public static void open() {
        boolean mac = com.formdev.flatlaf.util.SystemInfo.isMacOS;
        if (mac) {
            System.setProperty("apple.laf.useScreenMenuBar", "true");
        }
        Appearance appearance = new Appearance();
        appearance.start();
        JFrame window = new JFrame("Yonaka Notes");
        window.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        NotebookFiles files = installEditor(window.getRootPane(), appearance);
        if (mac && Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_PREFERENCES)) {
            Desktop.getDesktop().setPreferencesHandler(event -> SwingUtilities.invokeLater(() -> appearance.choose(window)));
        } else {
            JMenu edit = window.getJMenuBar().getMenu(1);
            edit.addSeparator();
            edit.add(UiText.item("ui.settings")).addActionListener(event -> appearance.choose(window));
        }
        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                appearance.close();
                SwingUtilities.invokeLater(() -> System.exit(0));
            }

            @Override
            public void windowClosing(WindowEvent event) {
                files.requestQuit();
            }
        });
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
            Desktop.getDesktop().setQuitHandler((event, response) -> {
                response.cancelQuit();
                SwingUtilities.invokeLater(files::requestQuit);
            });
        }
        window.setSize(960, 720);
        window.setLocationRelativeTo(null);
        window.setVisible(true);
    }

    static NotebookFiles installEditor(JRootPane root) {
        return installEditor(root, new Appearance());
    }

    static NotebookFiles installEditor(JRootPane root, Appearance appearance) {
        return installEditor(root, appearance, () -> NotebookFiles.chooseFile(root, false), () -> NotebookFiles.chooseFile(root, true),
                message -> JOptionPane.showMessageDialog(root, message, I18n.text("file.title"), JOptionPane.ERROR_MESSAGE),
                () -> confirmLeaving(root), () -> SwingUtilities.getWindowAncestor(root).dispose());
    }

    private static NotebookFiles.Decision confirmLeaving(JRootPane root) {
        String[] options = {I18n.text("file.save"), I18n.text("file.discard"), I18n.text("ui.cancel")};
        int answer = JOptionPane.showOptionDialog(root, I18n.text("file.confirm"), I18n.text("file.unsaved"),
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);
        return switch (answer) {
            case 0 -> NotebookFiles.Decision.SAVE;
            case 1 -> NotebookFiles.Decision.DISCARD;
            default -> NotebookFiles.Decision.CANCEL;
        };
    }

    static NotebookFiles installEditor(JRootPane root, Supplier<Path> chooseOpen, Supplier<Path> chooseSave, Consumer<String> showError,
                                       Supplier<NotebookFiles.Decision> confirm, Runnable quit) {
        return installEditor(root, new Appearance(), chooseOpen, chooseSave, showError, confirm, quit);
    }

    private static NotebookFiles installEditor(JRootPane root, Appearance appearance, Supplier<Path> chooseOpen,
                                               Supplier<Path> chooseSave, Consumer<String> showError,
                                               Supplier<NotebookFiles.Decision> confirm, Runnable quit) {
        PageCanvas page = new PageCanvas(NotebookFactory.createBlank());
        NotebookFiles files = new NotebookFiles(page, chooseOpen, chooseSave, showError, confirm, quit);
        JLabel position = new JLabel("", JLabel.TRAILING);
        JPanel editor = new JPanel(new BorderLayout());
        PageWorkspace workspace = new PageWorkspace(page);
        editor.add(new JScrollPane(workspace));
        PenToolbar toolbar = new PenToolbar(page, files);
        JPanel status = new JPanel(new BorderLayout());
        status.setBorder(javax.swing.BorderFactory.createEmptyBorder(3, 2, 3, 12));
        status.add(position, BorderLayout.EAST);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
        controls.add(EditorButton.history(page.undo, false));
        controls.add(EditorButton.history(page.redo, true));
        controls.add(new ZoomControl(workspace));
        status.add(controls, BorderLayout.WEST);
        editor.add(toolbar, BorderLayout.NORTH);
        editor.add(status, BorderLayout.SOUTH);
        root.getContentPane().add(editor);
        if (SwingUtilities.getWindowAncestor(root) instanceof JFrame window) {
            TabletInput tablet = new TabletInput(window, page);
            window.addWindowListener(tablet);
            window.addWindowFocusListener(tablet);
        }
        root.getContentPane().add(new PageSidebar(page, files, position), BorderLayout.WEST);

        JMenuBar menu = new JMenuBar();
        menu.add(files);
        JMenu edit = UiText.menu("menu.edit");
        edit.add(page.undo);
        edit.add(page.redo);
        edit.addSeparator();
        edit.add(toolbar.select);
        edit.add(toolbar.ink);
        menu.add(edit);
        JMenu view = UiText.menu("menu.view");
        view.add(UiText.item("zoom.window")).addActionListener(event -> workspace.setZoom(PageWorkspace.Mode.FIT_WINDOW, workspace.percent()));
        view.add(UiText.item("zoom.width")).addActionListener(event -> workspace.setZoom(PageWorkspace.Mode.FIT_WIDTH, workspace.percent()));
        view.add(UiText.item("zoom.actual")).addActionListener(event -> workspace.setZoom(PageWorkspace.Mode.MANUAL, 100));
        view.addSeparator();
        view.add(appearance.themeMenu());
        menu.add(view);
        menu.add(new PageMenu(page, files, () -> NotebookFiles.chooseImage(root)));
        JMenu help = UiText.menu("menu.help");
        help.add(UiText.item("help.about")).addActionListener(event -> JOptionPane.showMessageDialog(root,
                I18n.text("about.description"), I18n.text("help.about"), JOptionPane.INFORMATION_MESSAGE));
        menu.add(help);
        root.setJMenuBar(menu);
        return files;
    }
}
