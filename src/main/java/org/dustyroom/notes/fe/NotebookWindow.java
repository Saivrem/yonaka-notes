package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.WindowConstants;
import org.dustyroom.notes.be.services.InkPen;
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
        installEditor(root, () -> NotebookFiles.chooseFile(root, false), () -> NotebookFiles.chooseFile(root, true),
                message -> JOptionPane.showMessageDialog(root, message, "Notebook file", JOptionPane.ERROR_MESSAGE));
    }

    static void installEditor(JRootPane root, Supplier<Path> chooseOpen, Supplier<Path> chooseSave, Consumer<String> showError) {
        PageCanvas page = new PageCanvas(NotebookFactory.createBlank());
        root.getContentPane().add(new JScrollPane(page));

        JSpinner width = new JSpinner(new SpinnerNumberModel(InkPen.DEFAULT_WIDTH, 1, InkPen.MAX_WIDTH, 1));
        width.addChangeListener(event -> page.setPenWidth((int) width.getValue()));
        JLabel label = new JLabel("Pen width (px)");
        label.setLabelFor(width);
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEADING));
        tools.add(label);
        tools.add(width);
        root.getContentPane().add(tools, BorderLayout.NORTH);

        JMenuBar menu = new JMenuBar();
        menu.add(new NotebookFiles(page, chooseOpen, chooseSave, showError));
        root.setJMenuBar(menu);
    }
}
