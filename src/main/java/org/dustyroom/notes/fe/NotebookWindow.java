package org.dustyroom.notes.fe;

import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.WindowConstants;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.NotebookFactory;

public final class NotebookWindow {
    private NotebookWindow() {
    }

    public static void open() {
        JFrame window = new JFrame("Yonaka Notes");
        window.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        installEditor(window.getRootPane());
        window.setSize(960, 720);
        window.setLocationRelativeTo(null);
        window.setVisible(true);
    }

    static void installEditor(JRootPane root) {
        installEditor(root, () -> OpenNotebook.chooseFile(root),
                message -> JOptionPane.showMessageDialog(root, message, "Open TIFF", JOptionPane.ERROR_MESSAGE));
    }

    static void installEditor(JRootPane root, Supplier<Path> chooseFile, Consumer<String> showError) {
        JLabel page = new JLabel();
        page.setHorizontalAlignment(SwingConstants.CENTER);
        root.getContentPane().add(new JScrollPane(page));

        JMenuItem newNotebook = new JMenuItem("New Notebook");
        newNotebook.addActionListener(event -> openBlankNotebook(page));
        JMenu file = new JMenu("File");
        file.add(newNotebook);
        JMenuItem open = new JMenuItem("Open…");
        open.addActionListener(event -> {
            Path path = chooseFile.get();
            if (path == null) {
                return;
            }

            file.setEnabled(false);
            new OpenNotebook(path, notebook -> showPage(page, notebook), showError, () -> file.setEnabled(true))
                    .execute();
        });
        file.add(open);
        JMenuBar menu = new JMenuBar();
        menu.add(file);
        root.setJMenuBar(menu);

        openBlankNotebook(page);
    }

    private static void openBlankNotebook(JLabel page) {
        showPage(page, NotebookFactory.createBlank());
    }

    private static void showPage(JLabel page, Notebook notebook) {
        page.setIcon(new ImageIcon(notebook.page()));
    }
}
