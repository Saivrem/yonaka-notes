package org.dustyroom.notes.fe;

import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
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
        JLabel page = new JLabel();
        page.setHorizontalAlignment(SwingConstants.CENTER);
        root.getContentPane().add(new JScrollPane(page));

        JMenuItem newNotebook = new JMenuItem("New Notebook");
        newNotebook.addActionListener(event -> openBlankNotebook(page));
        JMenu file = new JMenu("File");
        file.add(newNotebook);
        JMenuBar menu = new JMenuBar();
        menu.add(file);
        root.setJMenuBar(menu);

        openBlankNotebook(page);
    }

    private static void openBlankNotebook(JLabel page) {
        Notebook notebook = NotebookFactory.createBlank();
        page.setIcon(new ImageIcon(notebook.page()));
    }
}
