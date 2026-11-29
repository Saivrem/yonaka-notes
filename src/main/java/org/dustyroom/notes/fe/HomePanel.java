package org.dustyroom.notes.fe;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.icons.FlatFileViewDirectoryIcon;
import com.formdev.flatlaf.util.UIScale;
import java.awt.*;
import java.nio.file.Files;
import java.util.ArrayList;
import org.dustyroom.notes.be.io.TiffLayers;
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
import org.dustyroom.notes.be.models.NotebookCover;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.be.persistence.RecentNotebooks.Entry;
import org.dustyroom.notes.fe.i18n.UiText;

final class HomePanel extends JPanel implements AutoCloseable {
    private final RecentNotebooks store;
    private final Supplier<Path> notebookFolder;
    private final NotebookFiles files;
    private final Consumer<String> error;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("home-files").factory());
    private List<Entry> entries = new ArrayList<>();
    private final HomeCards books = new HomeCards();
    private final JPanel library = new JPanel(new BorderLayout(0, 16));
    private final JPanel overlay = new JPanel(null) {
        @Override protected void paintComponent(Graphics graphics) {
            graphics.setColor(new Color(0, 0, 0, 105));
            graphics.fillRect(0, 0, getWidth(), getHeight());
        }

        @Override public void doLayout() {
            int width = Math.min(740, Math.max(1, getWidth() - 24));
            int height = Math.min(550, Math.max(1, getHeight() - 24));
            inspector.setBounds((getWidth() - width) / 2, (getHeight() - height) / 2, width, height);
        }
    };
    private final JLabel size = new JLabel();
    private final JPanel thumbnails = new JPanel(new FlowLayout(FlowLayout.LEADING));
    private final JButton previous = new JButton("‹");
    private final JButton next = new JButton("›");
    private final JButton close = UiText.button("home.close");
    private boolean showingDetails;
    private int previewRequest;
    private static final int PREVIEW_COUNT = 5;
    private int previewStart;
    private final JScrollPane scroll = new JScrollPane(books);
    private final JPanel inspector = new JPanel(new BorderLayout(0, 12));
    private final JTextField title = new JTextField();
    private final JTextArea description = new JTextArea(6, 20);
    private final CoverPicker covers = new CoverPicker(this::controls);
    private final JLabel pages = new JLabel();
    private final JTextArea location = new JTextArea();
    private final JLabel notice = new JLabel();
    private final JButton save = UiText.button("file.save");
    private final JButton open = UiText.button("home.openBook");
    private final JButton create = UiText.button("file.new");
    private final JButton browse = new JButton();
    private final JToggleButton grid = new JToggleButton();
    private final JToggleButton list = new JToggleButton();
    private final JPanel views = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
    private Entry selected;
    private boolean active;
    private boolean editingFile;
    private boolean loading;
    private int generation;

    HomePanel(NotebookFiles files, RecentNotebooks store, Supplier<Path> notebookFolder, Consumer<String> error) {
        super(new BorderLayout(16, 16));
        this.files = files;
        this.notebookFolder = notebookFolder;
        this.store = store;
        this.error = error;
        setBorder(BorderFactory.createEmptyBorder(20, 24, 18, 24));
        JLabel heading = new JLabel("Yonaka Notes ・ 夜中");
        JLabel motto = new JLabel("もう少し書いていましょう。");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 26f));
        motto.setFont(motto.getFont().deriveFont(Font.PLAIN));
        JPanel titleBlock = new JPanel(new BorderLayout(0, 2));
        titleBlock.add(heading, BorderLayout.NORTH);
        titleBlock.add(motto, BorderLayout.SOUTH);

        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEADING, 10, 0));
        brand.add(new JLabel(NotebookWindow.applicationIcon(34)));
        brand.add(titleBlock);
        JPanel header = new JPanel(new BorderLayout());
        header.add(brand, BorderLayout.WEST);
        create.putClientProperty(FlatClientProperties.STYLE_CLASS, "newNotebook");
        create.setIcon(new NewNotebookIcon());
        create.setIconTextGap(8);

        browse.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_ROUND_RECT);
        FlatFileViewDirectoryIcon folder = new FlatFileViewDirectoryIcon();
        folder.setScale(1.2f);
        browse.setIcon(folder);
        browse.setPreferredSize(UIScale.scale(new Dimension(44, 44)));
        UiText.tooltip(browse, "home.openBook");
        UiText.accessible(browse, "home.openBook");

        JPanel commands = new JPanel(new GridBagLayout());
        GridBagConstraints action = new GridBagConstraints();
        action.fill = GridBagConstraints.VERTICAL;
        commands.add(create, action);
        action.insets = new Insets(0, UIScale.scale(10), 0, 0);
        commands.add(browse, action);
        header.add(commands, BorderLayout.EAST);
        create.addActionListener(event -> files.getItem(0).doClick(0));
        browse.addActionListener(event -> files.getItem(1).doClick(0));
        ButtonGroup group = new ButtonGroup();
        for (JToggleButton button : List.of(grid, list)) {
            group.add(button);
            views.add(button);
            button.addActionListener(event -> layoutBooks());
        }
        UiText.text(grid, "home.grid");
        UiText.text(list, "home.list");
        grid.setSelected(true);
        JPanel top = new JPanel(new BorderLayout(0, 16));
        top.add(header, BorderLayout.NORTH);
        top.add(views, BorderLayout.SOUTH);
        library.add(top, BorderLayout.NORTH);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        library.add(scroll, BorderLayout.CENTER);
        JLayeredPane content = new JLayeredPane();
        content.setLayout(new OverlayLayout(content));
        overlay.setOpaque(false);
        overlay.addMouseListener(new java.awt.event.MouseAdapter() {});
        overlay.add(inspector);
        overlay.setVisible(false);
        content.add(overlay, JLayeredPane.MODAL_LAYER);
        content.add(library, JLayeredPane.DEFAULT_LAYER);
        inspector.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEtchedBorder(),
                BorderFactory.createEmptyBorder(16, 20, 12, 20)));
        add(content, BorderLayout.CENTER);
        add(notice, BorderLayout.SOUTH);
        UiText.accessible(books, "home.recent");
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
        JLabel heading = UiText.label("home.notebookDetails");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 22f));
        inspector.add(heading, BorderLayout.NORTH);
        addField(fields, "home.name", title, title);
        addField(fields, "home.description", description, new JScrollPane(description));
        addField(fields, "cover.label", covers, covers);
        fields.add(pages);
        JPanel strip = new JPanel(new BorderLayout());
        strip.setAlignmentX(LEFT_ALIGNMENT);
        strip.add(previous, BorderLayout.WEST);
        strip.add(thumbnails);
        strip.add(next, BorderLayout.EAST);
        fields.add(strip);
        UiText.accessible(previous, "home.previousPages");
        UiText.accessible(next, "home.nextPages");
        previous.addActionListener(event -> loadPages(previewStart - PREVIEW_COUNT));
        next.addActionListener(event -> loadPages(previewStart + PREVIEW_COUNT));
        fields.add(Box.createVerticalStrut(10));
        addField(fields, "home.location", location, location);
        fields.add(size);
        JPanel form = new JPanel(new BorderLayout());
        form.add(fields, BorderLayout.NORTH);
        JScrollPane formScroll = new JScrollPane(form);
        formScroll.setBorder(BorderFactory.createEmptyBorder());
        inspector.add(formScroll, BorderLayout.CENTER);
        JPanel commands = new JPanel(new FlowLayout(FlowLayout.TRAILING));
        commands.add(close);
        commands.add(save);
        commands.add(open);
        inspector.add(commands, BorderLayout.SOUTH);
        save.addActionListener(event -> saveDetails(this::showLibrary));
        inspector.registerKeyboardAction(event -> close.doClick(0), KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        close.addActionListener(event -> leave(() -> {
            if (folderRefreshPending) {
                enter();
            } else {
                showLibrary();
            }
        }));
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

    record Cover(BufferedImage image, int width, int height) implements Icon {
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
        books.display(entries, grid.isSelected(), entry -> {
            if (books.isEnabled()) {
                inspect(entry);
                openSelected();
            }
        }, entry -> {
            if (books.isEnabled()) {
                inspect(entry);
                showingDetails = true;
                overlay.setVisible(true);
                controls();
                loadPages(0);
                close.requestFocusInWindow();
            }
        }, entry -> remove(entry, false), this::confirmDelete);
        views.setVisible(!entries.isEmpty());
        scroll.setVisible(!entries.isEmpty());
        revalidate();
        repaint();
    }

    private void confirmDelete(Entry entry) {
        if (!books.isEnabled()) {
            return;
        }
        JButton cancel = UiText.button("ui.cancel");
        JButton delete = UiText.button("home.deleteConfirm");
        delete.setForeground(UIManager.getColor("Actions.Red"));
        JLabel message = UiText.label("home.deleteWarning");
        JTextArea path = new JTextArea(entry.path().toString(), 0, 36);
        path.setEditable(false);
        path.setLineWrap(true);
        path.setOpaque(false);
        JOptionPane pane = new JOptionPane(new Object[]{message, path}, JOptionPane.WARNING_MESSAGE,
                JOptionPane.DEFAULT_OPTION, null, new Object[]{cancel, delete}, cancel);
        JDialog dialog = pane.createDialog(this, I18n.text("home.deleteConfirm"));
        UiText.bind(dialog, "title", target -> target.setTitle(I18n.text("home.deleteConfirm")));
        cancel.addActionListener(event -> pane.setValue(cancel));
        delete.addActionListener(event -> pane.setValue(delete));
        dialog.getRootPane().setDefaultButton(cancel);
        try {
            dialog.setVisible(true);
        } finally {
            dialog.dispose();
        }
        if (pane.getValue() == delete) {
            remove(entry, true);
        }
    }

    private void remove(Entry entry, boolean fromDisk) {
        if (!books.isEnabled()) {
            return;
        }
        busy(() -> {
            if (fromDisk) {
                store.delete(entry, PaperStore.local());
            } else {
                store.hide(entry);
            }
            return null;
        }, ignored -> enter());
    }

    private void showLibrary() {
        showingDetails = false;
        previewRequest++;
        overlay.setVisible(false);
        controls();
        if (selected != null && active) {
            books.restoreFocus(selected.path());
        }
    }

    private void loadPages(int start) {
        Entry entry = selected;
        int request = ++previewRequest;
        previewStart = start;
        thumbnails.removeAll();
        thumbnails.revalidate();
        thumbnails.repaint();
        UiText.bind(size, "text", label -> label.setText(""));
        boolean readable = entry.details() != null;
        previous.setVisible(readable && start > 0);
        next.setVisible(readable && start + PREVIEW_COUNT < entry.details().pages());
        if (!readable) {
            return;
        }
        submit(() -> {
            List<TiffLayers.Page> pages = TiffLayers.read(entry.path());
            List<BufferedImage> images = new ArrayList<>();
            for (int i = start; i < Math.min(start + PREVIEW_COUNT, pages.size()); i++) {
                images.add(TiffReader.readDirectory(entry.path(), pages.get(i).image(), 90).image());
            }
            return new Previews(images, Files.size(entry.path()));
        }, result -> {
            if (request != previewRequest || !showingDetails) {
                return;
            }
            UiText.text(size, "home.size", result.bytes() / (1024.0 * 1024), result.bytes());
            int number = start;
            for (BufferedImage image : result.images()) {
                JLabel page = new JLabel(Integer.toString(++number), new Cover(image, 58, 72), SwingConstants.CENTER);
                page.setVerticalTextPosition(SwingConstants.BOTTOM);
                page.setHorizontalTextPosition(SwingConstants.CENTER);
                thumbnails.add(page);
            }
            thumbnails.revalidate();
            thumbnails.repaint();
        });
    }

    private record Previews(List<BufferedImage> images, long bytes) {}

    private void inspect(Entry entry) {
        selected = entry;
        NotebookInfo info = entry == null || entry.details() == null ? null : entry.details().info();
        covers.select(info == null ? NotebookCover.PAGE : info.cover());
        title.setText(info == null ? "" : info.title());
        description.setText(info == null ? "" : info.description());
        location.setText(entry == null ? "" : entry.path().toString());
        location.setCaretPosition(0);
        if (info == null) {
            UiText.text(pages, "home.unknownPages");
        } else {
            UiText.text(pages, "home.pages", entry.details().pages());
        }
        controls();
    }

    private boolean dirty() {
        if (!showingDetails || selected == null || selected.details() == null) return false;
        NotebookInfo info = selected.details().info();
        return covers.selected() != info.cover() || !title.getText().equals(info.title()) || !description.getText().equals(info.description());
    }

    private void controls() {
        boolean enabled = files.isEnabled() && !editingFile;
        close.setEnabled(enabled);
        previous.setEnabled(enabled);
        next.setEnabled(enabled);
        boolean browsing = enabled && !showingDetails;
        books.setEnabled(browsing && !loading);
        create.setEnabled(browsing);
        browse.setEnabled(browsing);
        grid.setEnabled(browsing && !loading);
        list.setEnabled(browsing && !loading);
        open.setEnabled(enabled && !loading && selected != null);
        boolean editable = enabled && !loading && selected != null && selected.details() != null;
        covers.setEnabled(editable);
        title.setEditable(editable);
        description.setEditable(editable);
        save.setEnabled(editable && dirty());
    }

    private boolean folderRefreshPending;

    void installReset(JMenu help, Appearance appearance) {
        if (help.getItemCount() > 0) {
            help.addSeparator();
        }
        JMenuItem reset = help.add(UiText.item("help.reset"));
        files.addPropertyChangeListener("enabled", event -> reset.setEnabled(files.isEnabled()));
        reset.addActionListener(event -> {
            String[] options = {I18n.text("ui.cancel"), I18n.text("help.resetAction")};
            int choice = JOptionPane.showOptionDialog(SwingUtilities.getWindowAncestor(this),
                    I18n.text("help.resetMessage"), I18n.text("help.reset"),
                    JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);
            if (choice == 1 && files.isEnabled()) {
                busy(() -> {
                    appearance.clearLocalSettings();
                    return null;
                }, ignored -> appearance.applyDefaults());
            }
        });
    }

    void folderChanged() {
        folderRefreshPending = true;
        if (active && !showingDetails) {
            enter();
        }
    }

    void enter() {
        folderRefreshPending = false;
        active = true;
        showLibrary();
        loading = true;
        controls();
        int request = ++generation;
        Point position = scroll.getViewport().getViewPosition();
        Path selection = selected == null ? null : selected.path();
        submit(() -> store.entries(notebookFolder.get()), entries -> {
            if (!active || request != generation) return;
            this.entries = new ArrayList<>(entries);
            selected = entries.stream()
                    .filter(entry -> entry.path().equals(selection))
                    .findFirst()
                    .orElse(null);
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
        showLibrary();
        generation++;
    }

    void remember(NotebookFiles.Document document, boolean opened) {
        if (document.path() != null) {
            submit(() -> { store.remember(document.path(), document.id(), opened); return null; }, ignored -> {});
        }
    }

    private void openSelected() {
        if (selected != null && files.isEnabled() && !loading) {
            files.open(selected.path());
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
                title.getText(), description.getText(), covers.selected());
        busy(() -> {
            TiffInfoWriter.save(entry.path(), expected, replacement);
            BufferedImage cover = store.remember(entry.path(), replacement.id(), false);
            return Entry.read(entry.path(), replacement.id(), cover,
                    new TiffReader.Details(replacement, entry.details().pages()));
        }, changed -> {
            entries.set(entries.indexOf(entry), changed);
            inspect(changed);
            layoutBooks();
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
                    boolean report = active || editingFile;
                    finished.run();
                    String message = I18n.text("home.error", failure.getMessage());
                    if (report) {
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
