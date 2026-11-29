package org.dustyroom.notes.fe;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.TiffInfoWriter;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.be.persistence.RecentNotebooks.Entry;
import org.dustyroom.notes.fe.i18n.UiText;

final class HomePanel extends JPanel implements AutoCloseable {
    private final RecentNotebooks store;
    private final NotebookFiles files;
    private final Supplier<Path> chooseFile;
    private final Consumer<String> error;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("home-files").factory());
    private final DefaultListModel<Entry> model = new DefaultListModel<>();
    private final JList<Entry> books = new JList<>(model);
    private final JScrollPane scroll = new JScrollPane(books);
    private final JPanel inspector = new JPanel(new BorderLayout(0, 12));
    private final JTextField title = new JTextField();
    private final JTextArea description = new JTextArea(6, 20);
    private final JLabel pages = new JLabel();
    private final JTextArea location = new JTextArea();
    private final JLabel notice = new JLabel();
    private final JButton save = UiText.button("file.save");
    private final JButton open = UiText.button("home.openBook");
    private final JButton create = UiText.button("file.new");
    private final JButton browse = UiText.button("file.open");
    private final JToggleButton grid = new JToggleButton();
    private final JToggleButton list = new JToggleButton();
    private final JPanel views = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
    private Entry selected;
    private boolean updating;
    private boolean active;
    private boolean editingFile;
    private boolean loading;
    private int generation;

    HomePanel(NotebookFiles files, RecentNotebooks store, Supplier<Path> chooseFile, Consumer<String> error) {
        super(new BorderLayout(16, 16));
        this.files = files;
        this.store = store;
        this.chooseFile = chooseFile;
        this.error = error;
        setBorder(BorderFactory.createEmptyBorder(20, 24, 18, 24));
        JLabel heading = UiText.label("home.title");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 26f));
        JPanel header = new JPanel(new BorderLayout());
        header.add(heading, BorderLayout.WEST);
        JPanel commands = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 0));
        commands.add(create);
        commands.add(browse);
        header.add(commands, BorderLayout.EAST);
        create.addActionListener(event -> files.getItem(0).doClick(0));
        browse.addActionListener(event -> files.getItem(1).doClick(0));
        ButtonGroup group = new ButtonGroup();
        for (JToggleButton button : List.of(grid, list)) {
            group.add(button);
            views.add(button);
            button.addActionListener(event -> {
                if (button == grid && dirty()) {
                    list.setSelected(true);
                    leave(() -> { grid.setSelected(true); layoutBooks(); });
                } else {
                    layoutBooks();
                }
            });
        }
        UiText.text(grid, "home.grid");
        UiText.text(list, "home.list");
        grid.setSelected(true);
        JPanel top = new JPanel(new BorderLayout(0, 16));
        top.add(header, BorderLayout.NORTH);
        top.add(views, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(inspector, BorderLayout.EAST);
        add(notice, BorderLayout.SOUTH);
        books.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        UiText.accessible(books, "home.recent");
        books.setCellRenderer(this::render);
        books.addListSelectionListener(event -> {
            if (updating || event.getValueIsAdjusting()) return;
            Entry next = books.getSelectedValue();
            if (dirty()) {
                updating = true;
                books.setSelectedValue(selected, false);
                updating = false;
                leave(() -> books.setSelectedValue(next, true));
            } else {
                inspect(next);
            }
        });
        books.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent event) {
                int index = books.locationToIndex(event.getPoint());
                if (SwingUtilities.isLeftMouseButton(event) && books.isEnabled() && index >= 0
                        && books.getCellBounds(index, index).contains(event.getPoint())
                        && (grid.isSelected() ? event.getClickCount() == 1 : event.getClickCount() == 2)) {
                    openSelected();
                }
            }
        });
        books.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "openNotebook");
        books.getActionMap().put("openNotebook", new AbstractAction() {
            public void actionPerformed(java.awt.event.ActionEvent event) { openSelected(); }
        });
        setupInspector();
        files.addPropertyChangeListener("enabled", event -> controls());
        layoutBooks();
    }

    private void setupInspector() {
        JPanel fields = new JPanel();
        fields.setLayout(new BoxLayout(fields, BoxLayout.Y_AXIS));
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        location.setEditable(false);
        location.setLineWrap(true);
        location.setOpaque(false);
        inspector.setPreferredSize(new Dimension(270, 200));
        addField(fields, "home.name", title, title);
        addField(fields, "home.description", description, new JScrollPane(description));
        fields.add(pages);
        fields.add(Box.createVerticalStrut(10));
        addField(fields, "home.location", location, location);
        inspector.add(fields, BorderLayout.NORTH);
        JPanel commands = new JPanel(new FlowLayout(FlowLayout.TRAILING));
        commands.add(save);
        commands.add(open);
        inspector.add(commands, BorderLayout.SOUTH);
        save.addActionListener(event -> saveDetails(() -> {}));
        open.addActionListener(event -> openSelected());
        DocumentListener changes = new DocumentListener() {
            public void insertUpdate(DocumentEvent event) { controls(); }
            public void removeUpdate(DocumentEvent event) { controls(); }
            public void changedUpdate(DocumentEvent event) { controls(); }
        };
        title.getDocument().addDocumentListener(changes);
        description.getDocument().addDocumentListener(changes);
    }

    private static void addField(JPanel fields, String key, JComponent input, JComponent displayed) {
        JLabel label = UiText.label(key);
        label.setLabelFor(input);
        label.setAlignmentX(LEFT_ALIGNMENT);
        displayed.setAlignmentX(LEFT_ALIGNMENT);
        fields.add(label);
        fields.add(displayed);
        fields.add(Box.createVerticalStrut(12));
    }

    private Component render(JList<? extends Entry> owner, Entry entry, int index, boolean chosen, boolean focus) {
        boolean tiles = grid.isSelected();
        JLabel cell = (JLabel) new DefaultListCellRenderer().getListCellRendererComponent(owner, "", index, chosen, focus);
        cell.putClientProperty("html.disable", true);
        String caption = entry.missing() ? I18n.text("home.missing", entry.title()) : entry.title();
        cell.setText(caption);
        cell.setToolTipText(entry.path().toString());
        cell.setIcon(new Cover(entry.cover(), tiles ? 132 : 36, tiles ? 168 : 46));
        cell.setIconTextGap(8);
        if (tiles) {
            cell.setHorizontalAlignment(SwingConstants.CENTER);
            cell.setHorizontalTextPosition(SwingConstants.CENTER);
            cell.setVerticalTextPosition(SwingConstants.BOTTOM);
        }
        return cell;
    }

    private record Cover(BufferedImage image, int width, int height) implements Icon {
        public int getIconWidth() { return width; }
        public int getIconHeight() { return height; }
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            if (image == null) return;
            double scale = Math.min((double) width / image.getWidth(), (double) height / image.getHeight());
            int w = Math.max(1, (int) Math.round(image.getWidth() * scale));
            int h = Math.max(1, (int) Math.round(image.getHeight() * scale));
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setColor(UIManager.getColor("Panel.background"));
                g.fillRect(x, y, width, height);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(image, x + (width-w)/2, y + (height-h)/2, w, h, null);
            } finally { g.dispose(); }
        }
    }

    private void layoutBooks() {
        boolean tiles = grid.isSelected();
        books.setLayoutOrientation(tiles ? JList.HORIZONTAL_WRAP : JList.VERTICAL);
        books.setVisibleRowCount(-1);
        books.setFixedCellWidth(tiles ? 158 : -1);
        books.setFixedCellHeight(tiles ? 210 : 56);
        inspector.setVisible(!tiles && !model.isEmpty());
        views.setVisible(!model.isEmpty());
        scroll.setVisible(!model.isEmpty());
        revalidate();
        repaint();
    }

    private void inspect(Entry entry) {
        selected = entry;
        NotebookInfo info = entry == null || entry.details() == null ? null : entry.details().info();
        title.setText(info == null ? "" : info.title());
        description.setText(info == null ? "" : info.description());
        location.setText(entry == null ? "" : entry.path().toString());
        location.setCaretPosition(0);
        if (info == null) {
            UiText.text(pages, "home.unknownPages");
        } else {
            UiText.text(pages, "home.pages", entry.details().pages());
        }
        UiText.text(open, entry != null && entry.missing() ? "home.locate" : "home.openBook");
        controls();
    }

    private boolean dirty() {
        if (selected == null || selected.details() == null) return false;
        NotebookInfo info = selected.details().info();
        return !title.getText().equals(info.title()) || !description.getText().equals(info.description());
    }

    private void controls() {
        boolean enabled = files.isEnabled() && !editingFile;
        books.setEnabled(enabled && !loading);
        create.setEnabled(enabled);
        browse.setEnabled(enabled);
        grid.setEnabled(enabled && !loading);
        list.setEnabled(enabled && !loading);
        open.setEnabled(enabled && !loading && selected != null);
        boolean editable = enabled && !loading && selected != null && selected.details() != null;
        title.setEditable(editable);
        description.setEditable(editable);
        save.setEnabled(editable && dirty());
    }

    void enter() {
        active = true;
        loading = true;
        controls();
        int request = ++generation;
        Point position = scroll.getViewport().getViewPosition();
        Path selection = selected == null ? null : selected.path();
        submit(store::entries, entries -> {
            if (!active || request != generation) return;
            updating = true;
            model.clear();
            int index = 0;
            for (Entry entry : entries) {
                if (entry.path().equals(selection)) index = model.size();
                model.addElement(entry);
            }
            books.setSelectedIndex(model.isEmpty() ? -1 : index);
            updating = false;
            inspect(books.getSelectedValue());
            layoutBooks();
            scroll.getViewport().setViewPosition(position);
        }, () -> {
            if (request == generation) {
                loading = false;
                controls();
            }
        });
    }

    void exit() {
        active = false;
        generation++;
    }

    void remember(NotebookFiles.Document document, boolean opened) {
        if (document.path() != null) {
            submit(() -> { store.remember(document.path(), document.id(), opened); return null; }, ignored -> {});
        }
    }

    private void openSelected() {
        if (selected == null || !books.isEnabled()) return;
        if (!selected.missing()) {
            files.open(selected.path());
            return;
        }
        Path path = chooseFile.get();
        if (path != null) {
            Entry missing = selected;
            busy(() -> { store.locate(missing, path); return null; }, ignored -> enter());
        }
    }

    void leave(Runnable proceed) {
        if (!dirty()) {
            proceed.run();
            return;
        }
        int answer = JOptionPane.showConfirmDialog(this, I18n.text("home.saveChanges"),
                I18n.text("home.title"), JOptionPane.YES_NO_CANCEL_OPTION);
        if (answer == JOptionPane.YES_OPTION) {
            saveDetails(proceed);
        } else if (answer == JOptionPane.NO_OPTION) {
            inspect(selected);
            proceed.run();
        }
    }

    private void saveDetails(Runnable after) {
        Entry entry = selected;
        NotebookInfo expected = entry.details().info();
        NotebookInfo replacement = new NotebookInfo(Objects.requireNonNullElse(expected.id(), entry.id()),
                title.getText(), description.getText());
        busy(() -> {
            TiffInfoWriter.save(entry.path(), expected, replacement);
            if (!entry.id().equals(replacement.id())) {
                store.remember(entry.path(), replacement.id(), false);
            }
            return new Entry(entry.path(), replacement.id(), entry.cover(),
                    new TiffReader.Details(replacement, entry.details().pages()), false);
        }, changed -> {
            int index = model.indexOf(entry);
            updating = true;
            model.set(index, changed);
            updating = false;
            inspect(changed);
            after.run();
        });
    }

    private <T> void busy(Callable<T> operation, Consumer<T> success) {
        editingFile = true;
        files.setEnabled(false);
        submit(operation, success, () -> {
            editingFile = false;
            files.setEnabled(true);
        });
    }

    private <T> void submit(Callable<T> operation, Consumer<T> success) {
        submit(operation, success, () -> {});
    }

    private <T> void submit(Callable<T> operation, Consumer<T> success, Runnable finished) {
        worker.execute(() -> {
            T result;
            try {
                result = operation.call();
            } catch (Exception failure) {
                SwingUtilities.invokeLater(() -> {
                    finished.run();
                    String message = I18n.text("home.error", failure.getMessage());
                    if (active) {
                        error.accept(message);
                    } else {
                        notice.setText(message);
                    }
                });
                return;
            }
            SwingUtilities.invokeLater(() -> {
                finished.run();
                success.accept(result);
            });
        });
    }

    public void close() { worker.close(); }
}
