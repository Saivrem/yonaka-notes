package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Window;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;
import javax.swing.SwingUtilities;
import lombok.Getter;
import org.dustyroom.notes.be.persistence.RecentNotebook;
import org.dustyroom.notes.be.services.NotebookFactory;

final class NotebookScreens extends JPanel {
    private final JRootPane root;
    private final PageCanvas page = new PageCanvas(NotebookFactory.createBlank());
    @Getter
    private final NotebookFiles files;
    @Getter
    private final NotebookMenus menus;
    private final Consumer<String> fileError;
    private final Consumer<String> homeError;
    private final JPanel screens = new JPanel(new CardLayout());
    private HomePanel home;
    private NotebookEditor editor;
    private LookAndFeel preparedLook;
    private boolean starting;

    NotebookScreens(JRootPane root, Appearance appearance, NotebookLibrary library, Supplier<Path> chooseOpen,
                   Supplier<Path> chooseSave, Consumer<String> error, Supplier<SaveDecision> confirm, Runnable quit,
                   Consumer<String> homeError) {
        super(new BorderLayout());
        this.root = root;
        fileError = error;
        this.homeError = homeError;
        files = new NotebookFiles(page, appearance.profile, library, chooseOpen, chooseSave, this::showError, confirm,
                attachTablet(quit));
        menus = new NotebookMenus(root, appearance, files);
        add(screens, BorderLayout.CENTER);
        add(new SaveFailures(files), BorderLayout.SOUTH);
        files.addPropertyChangeListener("quitWaiting", event -> {
            Window window = SwingUtilities.getWindowAncestor(root);
            if (window != null) {
                window.setVisible(!Boolean.TRUE.equals(event.getNewValue()));
            }
        });
        root.setContentPane(this);
        appearance.folderChanged = () -> {
            if (home != null) {
                home.folderChanged();
            }
        };
    }

    private Runnable attachTablet(Runnable quit) {
        if (!(SwingUtilities.getWindowAncestor(root) instanceof JFrame window)) {
            return quit;
        }
        TabletInput tablet = new TabletInput(window, page);
        window.addWindowListener(tablet);
        window.addWindowFocusListener(tablet);
        return () -> {
            try {
                tablet.detach();
            } finally {
                quit.run();
            }
        };
    }

    void start(NotebookLaunch launch, StartupFiles requests) {
        starting = true;
        listenForDocuments();
        files.startLaunch(launch, () -> {
            requests.bind(this::openRequested);
            if (starting && !files.hasRequestedFiles()) {
                showHome(launch.getListing());
            }
        });
        if (starting && (requests.hasFiles() || launch.hasDocumentRequest())) {
            prepareEditor();
        }
    }

    private void openRequested(Path path) {
        Window window = SwingUtilities.getWindowAncestor(root);
        if (window != null && window.isShowing()) {
            window.toFront();
        }
        files.requestOpen(path);
    }

    private void listenForDocuments() {
        files.addPropertyChangeListener("documentOpening", event -> prepareEditor());
        files.addPropertyChangeListener("documentOpened", event -> {
            files.remember((NotebookDocument) event.getNewValue(), true);
            showEditor();
        });
        files.addPropertyChangeListener("documentSaved", event ->
                files.remember((NotebookDocument) event.getNewValue(), false));
    }

    private void showError(String message) {
        if (starting) {
            showHome();
        }
        fileError.accept(message);
    }

    private void showHome() {
        showHome(files.library.list());
    }

    private void showHome(CompletableFuture<List<RecentNotebook>> entries) {
        if (home == null) {
            home = new HomePanel(files, homeError);
            files.setHome(home);
            screens.add(home, "home");
        }
        files.setOnHome(true);
        CardLayout layout = (CardLayout) screens.getLayout();
        layout.show(screens, "home");
        menus.showHome();
        home.enter(entries);
        present();
    }

    private void prepareEditor() {
        if (editor == null) {
            preparedLook = UIManager.getLookAndFeel();
            editor = new NotebookEditor(root, page, files, this::showHome);
        }
    }

    void showEditor() {
        if (editor != null && editor.getParent() == screens && editor.isVisible()) {
            return;
        }
        if (home != null) {
            home.exit();
        }
        files.setOnHome(false);
        prepareEditor();
        if (editor.getParent() == null) {
            if (preparedLook != UIManager.getLookAndFeel()) {
                SwingUtilities.updateComponentTreeUI(editor);
            }
            screens.add(editor, "editor");
        }
        CardLayout layout = (CardLayout) screens.getLayout();
        layout.show(screens, "editor");
        menus.showEditor(editor);
        present();
    }

    private void present() {
        revalidate();
        repaint();
        if (starting) {
            starting = false;
            Window window = SwingUtilities.getWindowAncestor(root);
            if (window != null) {
                window.setVisible(true);
            }
        }
    }
}
