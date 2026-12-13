package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import java.beans.PropertyChangeListener;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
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
    private final Map<String, Runnable> removeRow = new HashMap<>();
    private final NotebookFiles files;

    SaveFailures(NotebookFiles files) {
        this.files = files;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setVisible(false);
        files.addPropertyChangeListener("saveFailure", event ->
                update((Path) event.getOldValue(), (Throwable) event.getNewValue()));
    }

    private void update(Path path, Throwable failure) {
        String key = path.toString();
        Runnable previous = removeRow.remove(key);
        if (previous != null) {
            previous.run();
        }
        if (failure != null) {
            JPanel row = new JPanel(new BorderLayout(8, 0));
            row.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 12));
            JLabel message = new JLabel();
            UiText.bind(message, "text", label -> {
                String detail = Objects.toString(failure.getLocalizedMessage(), failure.getClass().getSimpleName());
                String text = I18n.text("file.failure", I18n.text("op.save"), path, detail);
                label.setText(text);
                label.setToolTipText(text);
            });
            row.add(message, BorderLayout.CENTER);
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.TRAILING, 4, 0));
            JButton retry = actionButton("file.retrySave", key, event -> files.retrySave(path));
            JButton saveAs = actionButton("file.saveAs", key, event -> files.saveElsewhere(path));
            JButton discard = actionButton("file.discardPending", key, event -> confirmDiscard(path));
            actions.add(retry);
            actions.add(saveAs);
            actions.add(discard);
            row.add(actions, BorderLayout.LINE_END);
            Runnable update = () -> {
                boolean enabled = files.isEnabled();
                retry.setEnabled(enabled);
                saveAs.setVisible(files.canSaveElsewhere(path));
                saveAs.setEnabled(enabled);
                discard.setEnabled(enabled);
            };
            PropertyChangeListener listener = event -> update.run();
            files.addPropertyChangeListener("enabled", listener);
            files.addPropertyChangeListener("notebookReplaced", listener);
            update.run();
            removeRow.put(key, () -> {
                files.removePropertyChangeListener("enabled", listener);
                files.removePropertyChangeListener("notebookReplaced", listener);
                remove(row);
            });
            add(row);
        }
        setVisible(!removeRow.isEmpty());
        revalidate();
        repaint();
    }

    private static JButton actionButton(String key, String description, ActionListener listener) {
        JButton button = UiText.button(key);
        button.getAccessibleContext().setAccessibleDescription(description);
        button.addActionListener(listener);
        return button;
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
