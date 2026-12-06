package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import javax.swing.BorderFactory;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.JMenuItem;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import org.dustyroom.notes.fe.i18n.UiText;

/** Components and commands that need a document. */
final class NotebookEditor extends JPanel {
    final JMenu edit = UiText.menu("menu.edit");
    final JMenu view = UiText.menu("menu.view");
    final JMenu pageMenu;

    NotebookEditor(JRootPane root, PageCanvas page, NotebookFiles files, Runnable home) {
        super(new BorderLayout());
        JLabel position = new JLabel("", JLabel.TRAILING);
        PageWorkspace workspace = new PageWorkspace(page);
        PenToolbar toolbar = new PenToolbar(page, files, workspace, home);
        JPanel status = new JPanel(new GridBagLayout());
        status.setBorder(BorderFactory.createEmptyBorder(3, 12, 3, 12));
        GridBagConstraints cell = new GridBagConstraints();
        cell.gridx = 0;
        cell.gridy = 0;
        cell.weightx = 1;
        status.add(new ZoomControl(workspace), cell);
        cell.anchor = GridBagConstraints.LINE_END;
        status.add(position, cell);
        add(new PageScrollPane(workspace), BorderLayout.CENTER);
        add(toolbar, BorderLayout.NORTH);
        add(status, BorderLayout.SOUTH);

        PageSidebar sidebar = new PageSidebar(page, files, position);
        add(sidebar, BorderLayout.WEST);

        edit.add(page.undo);
        edit.add(page.redo);
        edit.addSeparator();
        edit.add(toolbar.select);
        edit.add(toolbar.ink);
        view.add(UiText.item("zoom.window")).addActionListener(event -> workspace.setZoom(ZoomMode.FIT_WINDOW, workspace.getPercent()));
        view.add(UiText.item("zoom.width")).addActionListener(event -> workspace.setZoom(ZoomMode.FIT_WIDTH, workspace.getPercent()));
        view.add(UiText.item("zoom.height")).addActionListener(event -> workspace.setZoom(ZoomMode.FIT_HEIGHT, workspace.getPercent()));
        view.add(UiText.item("zoom.actual")).addActionListener(event -> workspace.setZoom(ZoomMode.MANUAL, 100));
        int shortcut = NotebookWindow.menuShortcutMask();
        JMenuItem zoomIn = UiText.item("zoom.in");
        zoomIn.addActionListener(event -> workspace.stepZoom(1, null));
        zoomIn.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_EQUALS, shortcut | InputEvent.SHIFT_DOWN_MASK));
        view.add(zoomIn);
        JMenuItem zoomOut = UiText.item("zoom.out");
        zoomOut.addActionListener(event -> workspace.stepZoom(-1, null));
        zoomOut.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_MINUS, shortcut));
        view.add(zoomOut);
        for (int key : new int[]{KeyEvent.VK_EQUALS, KeyEvent.VK_PLUS, KeyEvent.VK_ADD}) {
            registerKeyboardAction(event -> zoomIn.doClick(0), KeyStroke.getKeyStroke(key, shortcut),
                    JComponent.WHEN_IN_FOCUSED_WINDOW);
        }
        registerKeyboardAction(event -> zoomOut.doClick(0), KeyStroke.getKeyStroke(KeyEvent.VK_SUBTRACT, shortcut),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        view.addSeparator();
        pageMenu = new PageMenu(page, files, () -> NotebookFiles.chooseImage(root));
    }
}
