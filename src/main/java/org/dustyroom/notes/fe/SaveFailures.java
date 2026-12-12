package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.fe.i18n.UiText;

/** Keeps failed destinations reachable after the user switches notebooks. */
final class SaveFailures extends JPanel {
    private final Map<Path, JPanel> rows = new HashMap<>();
    private final NotebookFiles files;

    SaveFailures(NotebookFiles files) {
        this.files = files;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setVisible(false);
        files.addPropertyChangeListener("saveFailure", event ->
                update((Path) event.getOldValue(), (String) event.getNewValue()));
    }

    private void update(Path path, String detail) {
        JPanel previous = rows.remove(path);
        if (previous != null) {
            remove(previous);
        }
        if (detail != null) {
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
            JLabel message = new JLabel();
            UiText.bind(message, "text", label -> {
                String text = I18n.text("file.failure", I18n.text("op.save"), path, detail);
                label.setText(text);
                label.setToolTipText(text);
            });
            row.add(message, BorderLayout.CENTER);
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.TRAILING, 4, 0));
            JButton retry = UiText.button("file.retrySave");
            retry.getAccessibleContext().setAccessibleDescription(path.toString());
            retry.addActionListener(event -> files.retrySave(path));
            JButton discard = UiText.button("file.discardPending");
            discard.getAccessibleContext().setAccessibleDescription(path.toString());
            discard.addActionListener(event -> confirmDiscard(path));
            actions.add(retry);
            actions.add(discard);
            row.add(actions, BorderLayout.LINE_END);
            rows.put(path, row);
            add(row);
        }
        setVisible(!rows.isEmpty());
        revalidate();
        repaint();
    }

    private void confirmDiscard(Path path) {
        String cancel = I18n.text("ui.cancel");
        String discard = I18n.text("file.discardPending");
        int choice = JOptionPane.showOptionDialog(this, I18n.text("file.confirmDiscardPending", path),
                discard, JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null,
                new String[]{cancel, discard}, cancel);
        if (choice == 1) {
            files.discardFailedSave(path);
        }
    }
}
