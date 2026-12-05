package org.dustyroom.notes.fe;

import com.formdev.flatlaf.util.SystemInfo;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.fe.i18n.UiText;
import java.awt.BorderLayout;
import org.dustyroom.notes.be.persistence.NotebookDraft;
import java.awt.CardLayout;
import java.awt.Container;
import java.awt.Component;
import java.util.Arrays;
import javax.swing.JMenuItem;
import javax.swing.JButton;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import javax.swing.JTextField;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.Taskbar;
import java.awt.Image;
import java.awt.image.BaseMultiResolutionImage;
import java.util.Objects;
import javax.swing.ImageIcon;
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
    private static final URI PROJECT = URI.create("https://github.com/Saivrem/yonaka-notes");
    private static final Image BRAND_IMAGE = new ImageIcon(Objects.requireNonNull(
            NotebookWindow.class.getResource("/org/dustyroom/notes/branding/yonaka-notes.png"))).getImage();

    private NotebookWindow() {
    }

    static int menuShortcutMask() {
        return GraphicsEnvironment.isHeadless() ? InputEvent.CTRL_DOWN_MASK
                : Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
    }

    static ImageIcon applicationIcon(int size) {
        Image standard = scaledBrandImage(size);
        Image retina = scaledBrandImage(size * 2);
        return new ImageIcon(new BaseMultiResolutionImage(standard, retina, BRAND_IMAGE));
    }

    private static Image scaledBrandImage(int size) {
        // ImageIcon waits for the filtered image before AWT queries its resolution.
        return new ImageIcon(BRAND_IMAGE.getScaledInstance(size, size, Image.SCALE_SMOOTH)).getImage();
    }

    static boolean usesBundleDockIcon(boolean mac, String launcherPath) {
        return mac && launcherPath != null;
    }

    public static void open(String... paths) {
        boolean mac = SystemInfo.isMacOS;
        if (mac) {
            System.setProperty("apple.laf.useScreenMenuBar", "true");
        }
        Appearance appearance = new Appearance();
        appearance.start();
        JFrame window = new JFrame("Yonaka Notes");
        window.setIconImage(BRAND_IMAGE);
        boolean bundleDockIcon = usesBundleDockIcon(mac, System.getProperty("jpackage.app-path"));
        if (!bundleDockIcon && Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
            Taskbar.getTaskbar().setIconImage(BRAND_IMAGE);
        }
        window.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        JRootPane root = window.getRootPane();
        NotebookFiles files = installEditor(root, appearance);
        if (mac && Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_PREFERENCES)) {
            Desktop.getDesktop().setPreferencesHandler(event -> SwingUtilities.invokeLater(() -> appearance.choose(window)));
        } else {
            JMenu edit = window.getJMenuBar().getMenu(1);
            edit.addSeparator();
            JMenuItem settings = edit.add(UiText.item("ui.settings"));
            settings.setName("settings");
            settings.addActionListener(event -> appearance.choose(window));
        }
        JMenu help = window.getJMenuBar().getMenu(4);
        HomePanel home = installHome(root, files,
                () -> NotebookFolder.selected(appearance.profile.preferences()), message -> JOptionPane.showMessageDialog(root, message, I18n.text("home.title"), JOptionPane.ERROR_MESSAGE));
        appearance.folderChanged = home::folderChanged;
        home.installReset(help, appearance);
        files.startDraft(new NotebookDraft(appearance.profile.directory()));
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
        if (mac && Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_OPEN_FILE)) {
            Desktop.getDesktop().setOpenFileHandler(event -> SwingUtilities.invokeLater(() -> {
                window.toFront();
                event.getFiles().forEach(file -> files.requestOpen(file.toPath()));
            }));
        }
        window.setVisible(true);
        for (String path : paths) {
            files.requestOpen(Path.of(path));
        }
    }

    static HomePanel installHome(JRootPane root, NotebookFiles files,
                                 Supplier<Path> notebookFolder, Consumer<String> error) {
        Container editor = root.getContentPane();
        PageSidebar sidebar = (PageSidebar) ((BorderLayout) editor.getLayout()).getLayoutComponent(BorderLayout.WEST);
        JButton back = UiText.button("home.back");
        sidebar.add(back, BorderLayout.NORTH);
        HomePanel home = new HomePanel(files, files.recent, notebookFolder, error);
        files.attachHome(home);
        CardLayout layout = new CardLayout();
        JPanel screens = new JPanel(layout);
        root.setContentPane(screens);
        screens.add(editor, "editor");
        screens.add(home, "home");

        JMenuBar menus = root.getJMenuBar();
        JMenu edit = menus.getMenu(1);
        JMenu view = menus.getMenu(2);
        JMenu page = menus.getMenu(3);
        JMenu help = menus.getMenu(4);
        Component[] editorActions = Arrays.stream(edit.getMenuComponents())
                .filter(item -> !"settings".equals(item.getName()))
                .toArray(Component[]::new);
        boolean hasSettings = editorActions.length < edit.getMenuComponentCount();
        Component[] zoomActions = Arrays.stream(view.getMenuComponents())
                .filter(item -> !(item instanceof JMenu))
                .toArray(Component[]::new);
        Consumer<Boolean> showHome = visible -> {
            files.setOnHome(visible);

            for (Component item : zoomActions) {
                item.setVisible(!visible);
            }
            for (Component item : editorActions) {
                item.setVisible(!visible);
            }
            if (visible == (page.getParent() == menus)) {
                // The macOS screen menu appends menus when they become visible again.
                menus.removeAll();
                menus.add(files);
                if (!visible || hasSettings) {
                    menus.add(edit);
                }
                menus.add(view);
                if (!visible) {
                    menus.add(page);
                }
                menus.add(help);
                menus.revalidate();
                menus.repaint();
            }
            layout.show(screens, visible ? "home" : "editor");
            if (visible) {
                home.enter();
            } else {
                home.exit();
            }
        };
        back.addActionListener(event -> files.goHome(() -> showHome.accept(true)));
        files.addPropertyChangeListener("enabled", event -> back.setEnabled(files.isEnabled()));
        files.addPropertyChangeListener("documentOpened", event -> {
            home.remember((NotebookFiles.Document) event.getNewValue(), true);
            showHome.accept(false);
        });
        files.addPropertyChangeListener("documentSaved", event ->
                home.remember((NotebookFiles.Document) event.getNewValue(), false));
        showHome.accept(true);
        return home;
    }

    static NotebookFiles installEditor(JRootPane root) {
        return installEditor(root, new Appearance());
    }

    static NotebookFiles installEditor(JRootPane root, Appearance appearance) {
        return installEditor(root, appearance, appearance.profile.recent(), () -> NotebookFiles.chooseFile(root, false, null), null,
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

    static NotebookFiles installEditor(JRootPane root, Supplier<Path> chooseOpen, Supplier<Path> chooseSave,
                                       Consumer<String> showError, Supplier<NotebookFiles.Decision> confirm, Runnable quit) {
        Appearance appearance = new Appearance();
        return installEditor(root, appearance, appearance.profile.recent(), chooseOpen, chooseSave, showError, confirm, quit);
    }

    static NotebookFiles installEditor(JRootPane root, Appearance appearance, RecentNotebooks recent, Supplier<Path> chooseOpen,
                                               Supplier<Path> chooseSave, Consumer<String> showError,
                                               Supplier<NotebookFiles.Decision> confirm, Runnable quit) {
        PageCanvas page = new PageCanvas(NotebookFactory.createBlank());
        Runnable close = quit;
        if (SwingUtilities.getWindowAncestor(root) instanceof JFrame window) {
            TabletInput tablet = new TabletInput(window, page);
            window.addWindowListener(tablet);
            window.addWindowFocusListener(tablet);
            close = () -> {
                try {
                    tablet.detach();
                } finally {
                    quit.run();
                }
            };
        }
        NotebookFiles files = new NotebookFiles(page, appearance.profile, recent, chooseOpen, chooseSave, showError, confirm, close);
        JLabel position = new JLabel("", JLabel.TRAILING);
        JPanel editor = new JPanel(new BorderLayout());
        PageWorkspace workspace = new PageWorkspace(page);
        editor.add(new JScrollPane(workspace));
        PenToolbar toolbar = new PenToolbar(page, files, workspace);
        JPanel status = new JPanel(new BorderLayout());
        status.setBorder(javax.swing.BorderFactory.createEmptyBorder(3, 2, 3, 12));
        status.add(position, BorderLayout.EAST);
        editor.add(toolbar, BorderLayout.NORTH);
        editor.add(status, BorderLayout.SOUTH);
        root.getContentPane().add(editor);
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
        if (SystemInfo.isMacOS && SwingUtilities.getWindowAncestor(root) instanceof JFrame
                && Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_ABOUT)) {
            Desktop.getDesktop().setAboutHandler(event -> SwingUtilities.invokeLater(() -> showAbout(root)));
        } else {
            help.add(UiText.item("help.about")).addActionListener(event -> showAbout(root));
        }
        menu.add(help);
        root.setJMenuBar(menu);
        return files;
    }

    private static void showAbout(JRootPane root) {
        JTextField address = new JTextField(PROJECT.toString());
        address.setEditable(false);
        address.getAccessibleContext().setAccessibleName(I18n.text("about.project"));
        Object link = address;
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            JButton project = UiText.button("about.project");
            project.setToolTipText(PROJECT.toString());
            project.addActionListener(event -> {
                try {
                    Desktop.getDesktop().browse(PROJECT);
                } catch (IOException | UnsupportedOperationException | SecurityException failure) {
                    JOptionPane.showMessageDialog(project, address, I18n.text("about.project"),
                            JOptionPane.INFORMATION_MESSAGE);
                }
            });
            link = project;
        }
        JOptionPane.showMessageDialog(root, new Object[]{aboutText(), link}, I18n.text("help.about"),
                JOptionPane.INFORMATION_MESSAGE, applicationIcon(64));
    }

    static String aboutText() {
        try (InputStream resource = Objects.requireNonNull(NotebookWindow.class.getResourceAsStream("/version.txt"))) {
            String version = new String(resource.readAllBytes(), StandardCharsets.UTF_8).strip();
            return """
                    %s
                    %s

                    %s""".formatted(I18n.text("about.description").stripTrailing(),
                    I18n.text("about.version", version), I18n.text("about.credits"));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
