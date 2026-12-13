package org.dustyroom.notes.fe;

import org.dustyroom.notes.be.io.TiffDetails;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.icons.FlatFileViewDirectoryIcon;
import com.formdev.flatlaf.util.UIScale;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.event.DocumentListener;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.TiffInfoWriter;
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.models.NotebookCover;
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.be.persistence.RecentNotebook;
import org.dustyroom.notes.be.utils.DocumentPaths;
import org.dustyroom.notes.fe.i18n.UiText;

final class HomePanel extends JPanel {
    private static final String GRID_LAYOUT = "libraryGrid";

    private final RecentNotebooks store;
    private final NotebookFiles files;
    private final Consumer<String> error;
    private List<RecentNotebook> entries = new ArrayList<>();
    private List<Path> pending;
    private Set<String> saving = Set.of();
    private final HomeCards books = new HomeCards();
    private final JPanel library = new JPanel(new BorderLayout(0, 16));
    private final JLabel size = new JLabel();
    private final JButton close = UiText.button("home.close");
    private boolean showingDetails;
    private final JScrollPane scroll = new JScrollPane(books);
    private final JPanel inspector = new JPanel(new BorderLayout(0, 12));
    private final JPanel overlay = new HomeInspectorOverlay(inspector);
    private final JTextField title = new JTextField();
    private final JTextArea description = new JTextArea(6, 20);
    private final CoverPicker covers = new CoverPicker(this::detailsChanged);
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
    private RecentNotebook selected;
    private boolean active;
    private boolean editingFile;
    private boolean loading;
    private int generation;

    HomePanel(NotebookFiles files, Consumer<String> error) {
        super(new BorderLayout(16, 16));
        this.files = files;
        this.store = files.library.getStore();
        pending = files.getPendingPaths();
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
            button.addActionListener(event -> {
                files.profile.getPreferences().putBoolean(GRID_LAYOUT, grid.isSelected());
                layoutBooks();
            });
        }
        UiText.text(grid, "home.grid");
        UiText.text(list, "home.list");
        JPanel top = new JPanel(new BorderLayout(0, 16));
        top.add(header, BorderLayout.NORTH);
        top.add(views, BorderLayout.SOUTH);
        library.add(top, BorderLayout.NORTH);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        library.add(scroll, BorderLayout.CENTER);
        JLayeredPane content = new JLayeredPane();
        content.setLayout(new OverlayLayout(content));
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
        files.addPropertyChangeListener("pendingSaves", event -> updatePending(files.getPendingPaths()));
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
        DocumentListener changes = new DocumentChangeListener(this::detailsChanged);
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

    private void layoutBooks() {
        LinkedHashMap<String, RecentNotebook> cards = new LinkedHashMap<>();
        for (RecentNotebook entry : entries) {
            cards.put(entry.getPath().toString(), entry);
        }
        for (Path path : pending) {
            cards.computeIfAbsent(path.toString(), ignored -> new RecentNotebook(path, null, null, null, null));
        }
        books.display(List.copyOf(cards.values()), saving, grid.isSelected(), entry -> {
            if (books.isEnabled()) {
                inspect(entry);
                openSelected();
            }
        }, entry -> {
            if (canEdit(entry)) {
                files.cancelWaitingOpen();
                inspect(entry);
                showingDetails = true;
                overlay.setVisible(true);
                controls();
                loadSize(entry);
                close.requestFocusInWindow();
            }
        }, entry -> remove(entry, false), this::confirmDelete);
        views.setVisible(!cards.isEmpty());
        scroll.setVisible(!cards.isEmpty());
        revalidate();
        repaint();
    }

    private boolean canEdit(RecentNotebook entry) {
        return books.isEnabled() && !loading && !saving.contains(entry.getPath().toString());
    }

    private void confirmDelete(RecentNotebook entry) {
        if (!canEdit(entry)) {
            return;
        }
        JButton cancel = UiText.button("ui.cancel");
        JButton delete = UiText.button("home.deleteConfirm");
        delete.setForeground(UIManager.getColor("Actions.Red"));
        JLabel message = UiText.label("home.deleteWarning");
        JTextArea path = new JTextArea(entry.getPath().toString(), 0, 36);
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

    private void remove(RecentNotebook entry, boolean fromDisk) {
        if (!canEdit(entry)) {
            return;
        }
        busy(entry, () -> {
            if (fromDisk) {
                store.delete(entry, files.papers);
            } else {
                store.hide(entry);
            }
            return null;
        }, ignored -> enter());
    }

    private void showLibrary() {
        showingDetails = false;
        overlay.setVisible(false);
        controls();
        if (selected != null && active) {
            books.restoreFocus(selected.getPath());
        }
    }

    private void loadSize(RecentNotebook entry) {
        UiText.bind(size, "text", label -> label.setText(""));
        if (entry.getDetails() != null) {
            submit(() -> Files.size(entry.getPath()), bytes -> {
                if (showingDetails && selected == entry) {
                    UiText.text(size, "home.size", bytes / (1024.0 * 1024), bytes);
                }
            });
        }
    }

    private void inspect(RecentNotebook entry) {
        selected = entry;
        NotebookInfo info = entry == null || entry.getDetails() == null ? null : entry.getDetails().getInfo();
        covers.select(info == null ? NotebookCover.PAGE : info.getCover());
        title.setText(info == null ? "" : info.getTitle());
        description.setText(info == null ? "" : info.getDescription());
        location.setText(entry == null ? "" : entry.getPath().toString());
        location.setCaretPosition(0);
        if (info == null) {
            UiText.text(pages, "home.unknownPages");
        } else {
            UiText.text(pages, "home.pages", entry.getDetails().getPages());
        }
        controls();
    }

    private boolean dirty() {
        if (!showingDetails || selected == null || selected.getDetails() == null) return false;
        NotebookInfo info = selected.getDetails().getInfo();
        return covers.selected() != info.getCover() || !title.getText().equals(info.getTitle()) || !description.getText().equals(info.getDescription());
    }

    private void detailsChanged() {
        if (dirty()) {
            files.cancelWaitingOpen();
        }
        controls();
    }

    private void controls() {
        boolean enabled = files.isEnabled() && !editingFile;
        close.setEnabled(enabled);
        boolean browsing = enabled && !showingDetails;
        books.setEnabled(browsing && (!loading || !pending.isEmpty()));
        books.setEditable(!loading);
        create.setEnabled(browsing);
        browse.setEnabled(browsing);
        grid.setEnabled(browsing && !loading);
        list.setEnabled(browsing && !loading);
        open.setEnabled(enabled && !loading && selected != null);
        boolean editable = enabled && !loading && selected != null && selected.getDetails() != null
                && !saving.contains(selected.getPath().toString());
        covers.setEnabled(editable);
        title.setEditable(editable);
        description.setEditable(editable);
        save.setEnabled(editable && dirty());
    }

    private boolean folderRefreshPending;

    void folderChanged() {
        folderRefreshPending = true;
        if (active && !showingDetails) {
            enter();
        }
    }

    void enter() {
        enter(files.library.list());
    }

    void enter(CompletableFuture<List<RecentNotebook>> listing) {
        boolean useGrid = files.profile.getPreferences().getBoolean(GRID_LAYOUT, true);
        JToggleButton selectedView = useGrid ? grid : list;
        selectedView.setSelected(true);
        folderRefreshPending = false;
        active = true;
        showLibrary();
        refresh(listing);
    }

    private void updatePending(List<Path> paths) {
        pending = paths;
        if (active) {
            refresh(files.library.list());
        }
    }

    private static boolean readsPending(Path path, List<Path> destinations) {
        return destinations.stream()
                           .anyMatch(target -> DocumentPaths.readsDestination(target, path));
    }

    private void refresh(CompletableFuture<List<RecentNotebook>> listing) {
        int request = ++generation;
        List<Path> destinations = pending;
        Set<String> blocked = new HashSet<>();
        destinations.forEach(path -> blocked.add(path.toString()));
        saving = Set.copyOf(blocked);
        loading = true;
        layoutBooks();
        controls();
        if (!destinations.isEmpty()) {
            // Opens can proceed during the scan. Details and deletion wait for alias resolution.
            listing = listing.thenApplyAsync(loaded -> {
                for (RecentNotebook entry : loaded) {
                    Path path = entry.getPath();
                    if (readsPending(path, destinations)) {
                        blocked.add(path.toString());
                    }
                }
                return loaded;
            });
        }
        receive(listing, entries -> {
            if (!active || request != generation) return;
            Point position = scroll.getViewport().getViewPosition();
            saving = Set.copyOf(blocked);
            this.entries = new ArrayList<>(entries);
            if (!showingDetails && selected != null) {
                String selection = selected.getPath().toString();
                selected = entries.stream()
                        .filter(entry -> entry.getPath().toString().equals(selection))
                        .findFirst()
                        .orElse(null);
            }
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

    private void openSelected() {
        if (selected != null && files.isEnabled() && (!loading || !pending.isEmpty())) {
            files.open(selected.getPath());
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
        RecentNotebook entry = selected;
        NotebookInfo expected = entry.getDetails().getInfo();
        NotebookInfo replacement = new NotebookInfo(Objects.requireNonNullElse(expected.getId(), entry.getId()),
                title.getText(), description.getText(), covers.selected());
        busy(entry, () -> {
            TiffInfoWriter.save(entry.getPath(), expected, replacement);
            BufferedImage cover = store.remember(entry.getPath(), replacement.getId(), false);
            return RecentNotebook.read(entry.getPath(), replacement.getId(), cover,
                    new TiffDetails(replacement, entry.getDetails().getPages()));
        }, changed -> {
            String saved = entry.getPath().toString();
            entries.replaceAll(item -> item.getPath().toString().equals(saved) ? changed : item);
            inspect(changed);
            layoutBooks();
            after.run();
        });
    }

    private <T> void busy(RecentNotebook entry, Callable<T> operation, Consumer<T> success) {
        editingFile = true;
        files.setEnabled(false);
        List<Path> destinations = pending;
        submit(() -> {
            // The user may have redirected a link since the library was scanned.
            Path path = entry.getPath();
            if (readsPending(path, destinations)) {
                throw new IOException(I18n.text("file.destinationBusy", path.getFileName()));
            }
            return operation.call();
        }, success, () -> {
            editingFile = false;
            files.setEnabled(true);
        });
    }

    private <T> void submit(Callable<T> operation, Consumer<T> success) {
        submit(operation, success, () -> {});
    }

    private <T> void submit(Callable<T> operation, Consumer<T> success, Runnable finished) {
        receive(files.library.submit(operation), success, finished);
    }

    private <T> void receive(CompletableFuture<T> result, Consumer<T> success, Runnable finished) {
        result.whenCompleteAsync((value, failure) -> {
            boolean report = active || editingFile;
            finished.run();
            if (failure == null) {
                success.accept(value);
            } else {
                reportFailure(failure.getCause(), report);
            }
        }, SwingUtilities::invokeLater);
    }

    void reportFailure(Throwable failure, boolean report) {
        String message = I18n.text("home.error", failure.getMessage());
        if (report) {
            error.accept(message);
        } else {
            notice.setText(message);
        }
    }
}
