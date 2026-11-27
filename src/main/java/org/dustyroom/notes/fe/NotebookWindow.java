package org.dustyroom.notes.fe;

import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.WindowConstants;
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
        PageCanvas page = new PageCanvas(NotebookFactory.createBlank());
        root.getContentPane().add(new JScrollPane(page));

        JMenuItem newNotebook = new JMenuItem("New Notebook");
        newNotebook.addActionListener(event -> page.showNotebook(NotebookFactory.createBlank()));
        JMenu file = new JMenu("File");
        file.add(newNotebook);
        JMenuItem open = new JMenuItem("Open…");
        open.addActionListener(event -> {
            Path path = chooseFile.get();
            if (path == null) {
                return;
            }

            file.setEnabled(false);
            new OpenNotebook(path, page::showNotebook, showError, () -> file.setEnabled(true))
                    .execute();
        });
        file.add(open);
        JMenuBar menu = new JMenuBar();
        menu.add(file);
        root.setJMenuBar(menu);
    }
}
