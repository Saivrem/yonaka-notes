package org.dustyroom.notes.fe;

import com.formdev.flatlaf.util.SystemInfo;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Taskbar;
import java.awt.Toolkit;
import java.awt.event.InputEvent;
import java.awt.image.BaseMultiResolutionImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JRootPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.persistence.NotebookDraft;
import org.dustyroom.notes.fe.i18n.UiText;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class NotebookWindow {
    private static final URI PROJECT = URI.create("https://github.com/Saivrem/yonaka-notes");
    private static final Image BRAND_IMAGE = new ImageIcon(Objects.requireNonNull(
            NotebookWindow.class.getResource("/org/dustyroom/notes/branding/yonaka-notes.png"))).getImage();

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
        open(StartupFiles.listen(paths));
    }

    public static void open(StartupFiles requests) {
        boolean mac = SystemInfo.isMacOS;
        Appearance appearance = new Appearance();
        NotebookLibrary library = new NotebookLibrary(appearance.profile.recent(), appearance.profile.getPreferences());
        NotebookDraft draft = new NotebookDraft(appearance.profile.getDirectory());
        NotebookLaunch launch = new NotebookLaunch(draft, library, appearance.profile.papers(), requests);
        appearance.start();
        JFrame window = new JFrame("Yonaka Notes");
        window.setIconImage(BRAND_IMAGE);
        boolean bundleDockIcon = usesBundleDockIcon(mac, System.getProperty("jpackage.app-path"));
        if (!bundleDockIcon && Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
            Taskbar.getTaskbar().setIconImage(BRAND_IMAGE);
        }
        window.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        JRootPane root = window.getRootPane();
        NotebookScreens screens = new NotebookScreens(root, appearance, library,
                () -> NotebookFiles.chooseFile(root, false, null), null,
                message -> showError(root, message, "file.title"), () -> confirmLeaving(root), window::dispose,
                message -> showError(root, message, "home.title"));
        screens.getMenus().installSettings(window, appearance);
        NotebookFiles files = screens.getFiles();
        window.addWindowListener(new NotebookCloseHandler(files, appearance));
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
            Desktop.getDesktop().setQuitHandler((event, response) -> {
                response.cancelQuit();
                SwingUtilities.invokeLater(files::requestQuit);
            });
        }
        window.setSize(960, 720);
        window.setLocationRelativeTo(null);
        // Keep AWT alive while the first document loads. The selected screen shows the window.
        window.addNotify();
        screens.start(launch, requests);
    }

    private static void showError(JRootPane root, String message, String titleKey) {
        JOptionPane.showMessageDialog(root, message, I18n.text(titleKey), JOptionPane.ERROR_MESSAGE);
    }

    private static SaveDecision confirmLeaving(JRootPane root) {
        String[] options = {I18n.text("file.save"), I18n.text("file.discard"), I18n.text("ui.cancel")};
        int answer = JOptionPane.showOptionDialog(root, I18n.text("file.confirm"), I18n.text("file.unsaved"),
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);
        return switch (answer) {
            case 0 -> SaveDecision.SAVE;
            case 1 -> SaveDecision.DISCARD;
            default -> SaveDecision.CANCEL;
        };
    }

    static void showAbout(JRootPane root) {
        JTextField address = linkField(PROJECT, "about.project");
        Object link = address;
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            JButton project = UiText.button("about.project");
            project.setToolTipText(PROJECT.toString());
            project.addActionListener(event -> openLink(project, PROJECT, "about.project"));
            link = project;
        }
        JOptionPane.showMessageDialog(root, new Object[]{aboutText(), link}, I18n.text("help.about"),
                JOptionPane.INFORMATION_MESSAGE, applicationIcon(64));
    }

    static void reportIssue(JRootPane root) {
        openLink(root, URI.create(PROJECT + "/issues/new"), "help.reportIssue");
    }

    private static void openLink(Component parent, URI uri, String title) {
        try {
            Desktop.getDesktop().browse(uri);
        } catch (IOException | UnsupportedOperationException | SecurityException failure) {
            JOptionPane.showMessageDialog(parent, linkField(uri, title), I18n.text(title),
                    JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private static JTextField linkField(URI uri, String title) {
        JTextField address = new JTextField(uri.toString());
        address.setEditable(false);
        address.getAccessibleContext().setAccessibleName(I18n.text(title));
        return address;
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
