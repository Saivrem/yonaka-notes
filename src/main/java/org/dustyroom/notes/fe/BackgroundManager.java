package org.dustyroom.notes.fe;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.persistence.BackgroundLibrary;
import org.dustyroom.notes.be.persistence.BackgroundLibrary.Entry;
import org.dustyroom.notes.fe.i18n.UiText;

final class BackgroundManager extends JPanel {
    private final BackgroundLibrary library;
    private final JList<Entry> list = new JList<>();
    private final JTextField title = new JTextField(20);
    private final JTextArea description = new JTextArea(5, 22);
    private final JLabel preview = UiText.label("paper.empty");
    private final JButton add = UiText.button("paper.import");
    private final JButton remove = UiText.button("paper.remove");
    private final JButton save = UiText.button("file.save");
    private Entry current;
    private boolean busy;
    private boolean selecting;

    static void open(Component parent, BackgroundLibrary library) {
        Window owner = SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, Dialog.ModalityType.APPLICATION_MODAL);
        UiText.bind(dialog, "title", target -> target.setTitle(I18n.text("paper.manage")));
        BackgroundManager manager = new BackgroundManager(library);
        dialog.setContentPane(manager);
        dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        dialog.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) {
                if (!manager.busy && manager.canLeave()) {
                    dialog.dispose();
                }
            }
        });
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    BackgroundManager(BackgroundLibrary library) {
        super(new BorderLayout(16, 12));
        this.library = library;
        setBorder(BorderFactory.createEmptyBorder(16, 16, 12, 16));
        JPanel sidebar = new JPanel(new BorderLayout(0, 6));
        JLabel heading = UiText.label("paper.library");
        heading.setLabelFor(list);
        sidebar.add(heading, BorderLayout.NORTH);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> items, Object value, int index,
                                                                     boolean selected, boolean focus) {
                putClientProperty("html.disable", true);
                return super.getListCellRendererComponent(items, value, index, selected, focus);
            }
        });
        JScrollPane scroll = new JScrollPane(list);
        scroll.setPreferredSize(new Dimension(200, 250));
        sidebar.add(scroll);
        add(sidebar, BorderLayout.WEST);
        preview.setHorizontalAlignment(SwingConstants.CENTER);
        preview.setPreferredSize(new Dimension(180, 240));
        UiText.accessible(preview, "paper.preview");
        add(preview, BorderLayout.CENTER);
        JPanel fields = new JPanel(new BorderLayout(0, 10));
        fields.add(field("paper.title", title, title), BorderLayout.NORTH);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        fields.add(field("paper.description", description, new JScrollPane(description)));
        add(fields, BorderLayout.EAST);
        JPanel actions = new JPanel(new BorderLayout());
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
        left.add(add);
        left.add(remove);
        actions.add(left, BorderLayout.WEST);
        actions.add(save, BorderLayout.EAST);
        add(actions, BorderLayout.SOUTH);
        DocumentListener edits = new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { controls(); }
            public void removeUpdate(DocumentEvent e) { controls(); }
            public void changedUpdate(DocumentEvent e) { controls(); }
        };
        title.getDocument().addDocumentListener(edits);
        description.getDocument().addDocumentListener(edits);
        list.addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && !selecting) {
                if (canLeave()) {
                    select(list.getSelectedValue());
                } else {
                    highlight(current);
                }
            }
        });
        save.addActionListener(event -> {
            String name = title.getText();
            String notes = description.getText();
            Entry selected = current;
            refreshAfter(() -> {
                library.save(selected, name, notes);
                return selected.file();
            });
        });
        add.addActionListener(event -> {
            Path source = NotebookFiles.chooseImage(this);
            if (source != null && canLeave()) {
                refreshAfter(() -> {
                    library.importImage(source);
                    return library.directory().resolve(source.getFileName());
                });
            }
        });
        remove.addActionListener(event -> {
            Entry selected = current;
            if (confirm(I18n.text("paper.confirmRemove", selected.title()))) {
                refreshAfter(() -> {
                    library.remove(selected);
                    return null;
                });
            }
        });
        refreshAfter(() -> null);
    }

    private static JPanel field(String key, JComponent input, Component view) {
        JPanel field = new JPanel(new BorderLayout(0, 6));
        JLabel label = UiText.label(key);
        label.setLabelFor(input);
        field.add(label, BorderLayout.NORTH);
        field.add(view);
        return field;
    }

    private void highlight(Entry entry) {
        selecting = true;
        list.setSelectedValue(entry, true);
        selecting = false;
    }

    private boolean dirty() {
        return current != null && (!title.getText().equals(current.title())
                || !description.getText().equals(current.description()));
    }

    private boolean confirm(String message) {
        return JOptionPane.showConfirmDialog(this, message, I18n.text("paper.manage"),
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    private boolean canLeave() {
        return !dirty() || confirm(I18n.text("paper.discard"));
    }

    private void controls() {
        list.setEnabled(!busy);
        add.setEnabled(!busy);
        boolean editable = !busy && current != null;
        title.setEnabled(editable);
        description.setEnabled(editable);
        remove.setEnabled(editable);
        save.setEnabled(editable && dirty() && !title.getText().isBlank());
    }

    private record LibraryView(List<Entry> items, Path preferred) {}

    private void refreshAfter(Callable<Path> change) {
        run(() -> {
            Path preferred = change.call();
            return new LibraryView(library.entries(), preferred);
        }, view -> {
            selecting = true;
            list.setListData(view.items().toArray(Entry[]::new));
            selecting = false;
            Entry selected = view.items().stream()
                    .filter(entry -> entry.file().equals(view.preferred()))
                    .findFirst()
                    .orElse(view.items().isEmpty() ? null : view.items().getFirst());
            highlight(selected);
            select(selected);
        });
    }

    private void select(Entry entry) {
        busy = entry != null;
        current = entry;
        title.setText(entry == null ? "" : entry.title());
        description.setText(entry == null ? "" : entry.description());
        preview.setIcon(null);
        if (entry == null) {
            UiText.text(preview, "paper.empty");
        } else {
            UiText.text(preview, "paper.loading");
            run(() -> BackgroundLibrary.preview(entry.file(), 480), image -> {
                UiText.bind(preview, "text", label -> label.setText(null));
                preview.setIcon(new HomePanel.Cover(image, 180, 240));
            });
        }
        controls();
    }

    private <T> void run(Callable<T> job, Consumer<T> done) {
        busy = true;
        controls();
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return job.call(); }
            @Override protected void done() {
                busy = false;
                try {
                    done.accept(get());
                } catch (ExecutionException failed) {
                    UiText.text(preview, "paper.unavailable");
                    JOptionPane.showMessageDialog(BackgroundManager.this, failed.getCause().getLocalizedMessage(),
                            I18n.text("paper.manage"), JOptionPane.ERROR_MESSAGE);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                } finally {
                    controls();
                }
            }
        }.execute();
    }
}
