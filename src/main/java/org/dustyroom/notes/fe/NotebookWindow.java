package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Desktop;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.SwingUtilities;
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
        window.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        NotebookFiles files = installEditor(window.getRootPane());
        window.addWindowListener(new WindowAdapter() {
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
        return installEditor(root, () -> NotebookFiles.chooseFile(root, false), () -> NotebookFiles.chooseFile(root, true),
                message -> JOptionPane.showMessageDialog(root, message, "Notebook file", JOptionPane.ERROR_MESSAGE),
                () -> confirmLeaving(root), () -> SwingUtilities.getWindowAncestor(root).dispose());
    }

    private static NotebookFiles.Decision confirmLeaving(JRootPane root) {
        String[] options = {"Save", "Discard", "Cancel"};
        int answer = JOptionPane.showOptionDialog(root, "Save changes to this notebook?", "Unsaved changes",
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);
        return switch (answer) {
            case 0 -> NotebookFiles.Decision.SAVE;
            case 1 -> NotebookFiles.Decision.DISCARD;
            default -> NotebookFiles.Decision.CANCEL;
        };
    }

    static NotebookFiles installEditor(JRootPane root, Supplier<Path> chooseOpen, Supplier<Path> chooseSave, Consumer<String> showError,
                                       Supplier<NotebookFiles.Decision> confirm, Runnable quit) {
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
        NotebookFiles files = new NotebookFiles(page, chooseOpen, chooseSave, showError, confirm, quit);
        menu.add(files);
        root.setJMenuBar(menu);
        return files;
    }
}
