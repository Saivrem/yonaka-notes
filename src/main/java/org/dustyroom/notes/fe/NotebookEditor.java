package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import org.dustyroom.notes.fe.i18n.UiText;

/** Components and commands that need a document. */
final class NotebookEditor extends JPanel {
    final JMenu edit = UiText.menu("menu.edit");
    final JMenu view = UiText.menu("menu.view");
    final JMenu pageMenu;

    NotebookEditor(JRootPane root, PageCanvas page, NotebookFiles files, Runnable home) {
        super(new BorderLayout());
        JPanel body = new JPanel(new BorderLayout());
        JLabel position = new JLabel("", JLabel.TRAILING);
        PageWorkspace workspace = new PageWorkspace(page);
        PenToolbar toolbar = new PenToolbar(page, files, workspace);
        JPanel status = new JPanel(new BorderLayout());
        status.setBorder(BorderFactory.createEmptyBorder(3, 2, 3, 12));
        status.add(position, BorderLayout.EAST);
        body.add(new JScrollPane(workspace), BorderLayout.CENTER);
        body.add(toolbar, BorderLayout.NORTH);
        body.add(status, BorderLayout.SOUTH);

        PageSidebar sidebar = new PageSidebar(page, files, position);
        JButton back = UiText.button("home.back");
        back.addActionListener(event -> files.goHome(home));
        files.addPropertyChangeListener("enabled", event -> back.setEnabled(files.isEnabled()));
        sidebar.add(back, BorderLayout.NORTH);
        add(sidebar, BorderLayout.WEST);
        add(body, BorderLayout.CENTER);

        edit.add(page.undo);
        edit.add(page.redo);
        edit.addSeparator();
        edit.add(toolbar.select);
        edit.add(toolbar.ink);
        view.add(UiText.item("zoom.window")).addActionListener(event -> workspace.setZoom(ZoomMode.FIT_WINDOW, workspace.getPercent()));
        view.add(UiText.item("zoom.width")).addActionListener(event -> workspace.setZoom(ZoomMode.FIT_WIDTH, workspace.getPercent()));
        view.add(UiText.item("zoom.actual")).addActionListener(event -> workspace.setZoom(ZoomMode.MANUAL, 100));
        view.addSeparator();
        pageMenu = new PageMenu(page, files, () -> NotebookFiles.chooseImage(root));
    }
}
