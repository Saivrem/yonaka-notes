package org.dustyroom.notes.fe;

import java.awt.Component;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.Publication;
import org.dustyroom.notes.be.io.Worksheet;
import org.dustyroom.notes.be.models.ImagePlacement;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.PageMove;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.SheetSize;
import org.dustyroom.notes.be.persistence.BackgroundEntry;
import org.dustyroom.notes.be.persistence.BackgroundLibrary;
import org.dustyroom.notes.be.persistence.NotebookDraft;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.be.services.NotebookFactory;
import org.dustyroom.notes.be.utils.DocumentPaths;
import org.dustyroom.notes.be.utils.RasterImages;
import org.dustyroom.notes.fe.i18n.UiText;

final class NotebookFiles extends JMenu {
    final NotebookLibrary library;
    private final PageCanvas page;
    private final Supplier<Path> chooseSave;
    private final Consumer<String> showError;

    @Setter(AccessLevel.PACKAGE)
    private Predicate<Path> confirmReplacement = this::askToReplace;
    private final Supplier<SaveDecision> confirm;
    private final Runnable quit;
    private final ExecutorService cleanup = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("notebook-cleanup").factory());
    private boolean handlingCommand;
    private final Deque<Path> requestedFiles = new ArrayDeque<>();
    final NotebookProfile profile;
    final PaperStore papers;
    private Publication currentDocument;
    private HomePanel home;
    private Throwable libraryFailure;
    private boolean onHome;

    private NotebookDraft draft;
    final NotebookSaves saves;
    NotebookCheckpoints checkpoints;
    private final Deque<Runnable> publications = new ArrayDeque<>();
    private boolean editingOnWorker;
    private boolean quitting;
    private boolean retryQuit;
    private boolean closing;
    // Only this operation may continue Quit. A restored window invalidates earlier callbacks.
    private CompletableFuture<Void> draftOperation;
    private Notebook failedDraft;
    private long openRequest;
    private boolean waitingToOpen;
    private long saveNumber;
    private long activePublication;
    @Getter(AccessLevel.PACKAGE)
    private List<Path> pendingPaths = List.of();

    void setHome(HomePanel home) {
        this.home = home;
        if (libraryFailure != null) {
            home.reportFailure(libraryFailure, false);
            libraryFailure = null;
        }
    }

    void remember(NotebookDocument document, boolean opened) {
        if (document.getPath() == null) {
            return;
        }
        library.submit(() -> library.getStore().remember(document.getPath(), document.getId(), opened))
                .whenCompleteAsync((cover, failure) -> {
                    if (failure == null) {
                        return;
                    }
                    if (home != null) {
                        home.reportFailure(failure.getCause(), onHome);
                    } else {
                        libraryFailure = failure.getCause();
                        System.getLogger(NotebookFiles.class.getName()).log(System.Logger.Level.WARNING,
                                "Could not update recent notebooks", libraryFailure);
                    }
                }, SwingUtilities::invokeLater);
    }

    void installReset(JMenu help, Appearance appearance, JRootPane root) {
        if (help.getItemCount() > 0) {
            help.addSeparator();
        }
        JMenuItem reset = help.add(UiText.item("help.reset"));
        Runnable updateReset = () -> reset.setEnabled(isEnabled() && pendingPaths.isEmpty());
        addPropertyChangeListener("enabled", event -> updateReset.run());
        addPropertyChangeListener("pendingSaves", event -> updateReset.run());
        reset.addActionListener(event -> {
            String[] options = {I18n.text("ui.cancel"), I18n.text("help.resetAction")};
            int choice = JOptionPane.showOptionDialog(root, I18n.text("help.resetMessage"),
                    I18n.text("help.reset"), JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
                    null, options, options[0]);
            if (choice == 1 && isEnabled()) {
                setEnabled(false);
                library.submit(() -> {
                    appearance.clearLocalSettings();
                    return null;
                }).whenCompleteAsync((ignored, failure) -> {
                    setEnabled(true);
                    if (failure == null) {
                        appearance.applyDefaults();
                    } else {
                        showError.accept(I18n.text("home.error", failure.getCause().getMessage()));
                    }
                    scheduleRequestedOpen();
                }, SwingUtilities::invokeLater);
            }
        });
    }

    void startLaunch(NotebookLaunch launch, Runnable settled) {
        draft = launch.getDraft();
        checkpoints = new NotebookCheckpoints(draft, saves.writer, cleanup, () -> onHome ? null : page.getNotebook(),
                notebook -> needsSave(notebook, latestSave()),
                () -> isEnabled() && !handlingCommand && !quitting && !page.gestureActive(),
                failure -> showError.accept(I18n.text("file.failure", I18n.text("op.save"),
                        I18n.text("file.notebook"), failure.getMessage())));
        setEnabled(false);
        page.setEnabled(false);
        CompletableFuture<Notebook> result = launch.getResult();
        result.whenCompleteAsync((ignored, failure) -> {
            Path path = launch.getPath();
            try {
                finishTask("op.open", path, result, notebook -> {
                    if (notebook != null) {
                        showDocument(launch.getPublication(), notebook);
                    }
                });
            } finally {
                settled.run();
            }
        }, SwingUtilities::invokeLater);
    }

    private void edited() {
        cancelWaitingOpen();
        retryQuit = false;
        if (!onHome && checkpoints != null) {
            checkpoints.changed();
        }
    }

    void cancelWaitingOpen() {
        if (waitingToOpen) {
            cancelOpen();
        }
    }

    private void cancelOpen() {
        waitingToOpen = false;
        openRequest++;
    }

    private void stopCheckpoint() {
        if (checkpoints != null) {
            checkpoints.stop();
        }
    }

    private void discardThen(boolean saved, Runnable proceed) {
        Notebook notebook = page.getNotebook();
        stopCheckpoint();
        if (saved || checkpoints == null || !checkpoints.owns(notebook)) {
            proceed.run();
            return;
        }
        setEnabled(false);
        page.setEnabled(false);
        CompletableFuture<Void> discard = discardDraft(notebook);
        discard.whenCompleteAsync((ignored, failure) -> finishTask("file.discard", null, discard,
                done -> proceed.run()), SwingUtilities::invokeLater);
    }

    private CompletableFuture<Void> discardDraft(Notebook notebook) {
        return CompletableFuture.runAsync(() -> {
            try {
                checkpoints.discard(notebook);
            } catch (IOException failure) {
                throw new CompletionException(failure);
            }
        }, saves.writer);
    }

    void setOnHome(boolean value) {
        onHome = value;
        page.setEnabled(!value);
        getItem(2).setEnabled(!value);
        getItem(3).setEnabled(!value);
    }

    NotebookFiles(PageCanvas page, NotebookProfile profile, NotebookLibrary library, Supplier<Path> chooseOpen,
                  Supplier<Path> chooseSave, Consumer<String> showError, Supplier<SaveDecision> confirm, Runnable quit) {
        this(page, profile, library, chooseOpen, chooseSave, showError, confirm, quit, Runtime.getRuntime().maxMemory() / 4);
    }

    NotebookFiles(PageCanvas page, NotebookProfile profile, NotebookLibrary library, Supplier<Path> chooseOpen,
                  Supplier<Path> chooseSave, Consumer<String> showError, Supplier<SaveDecision> confirm, Runnable quit,
                  long inkBudget) {
        saves = new NotebookSaves(this, inkBudget);
        UiText.text(this, "menu.file");
        this.page = page;
        this.profile = profile;
        this.papers = profile.papers();
        this.library = library;
        this.chooseSave = chooseSave;
        this.showError = showError;
        this.confirm = confirm;
        this.quit = quit;
        page.addPropertyChangeListener("ink", event -> edited());
        page.addPropertyChangeListener("page", event -> {
            if (Boolean.TRUE.equals(event.getNewValue())) {
                edited();
            }
        });
        page.addPropertyChangeListener("historyNavigation", event -> {
            if (!isEnabled()) {
                return;
            }
            boolean forward = Boolean.TRUE.equals(event.getNewValue());
            Notebook notebook = page.getNotebook();
            PageMove move = notebook.replayPageMove(forward);
            if (move != null) {
                pageMoved(move);
                return;
            }
            run(forward ? "edit.redo" : "edit.undo", currentPath(), () -> {
                if (forward) {
                    notebook.redo();
                } else {
                    notebook.undo();
                }
                return notebook;
            }, page::showNotebook);
        });

        int shortcut = NotebookWindow.menuShortcutMask();
        addItem("file.new", () -> leaveForBlank(() ->
                firePropertyChange("documentOpened", null, new NotebookDocument(null, page.getNotebook().getId()))))
                .setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_N, shortcut));
        addItem("file.open", () -> open(chooseOpen.get()))
                .setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O, shortcut));
        addItem("file.save", this::saveCurrent)
                .setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, shortcut));
        addItem("file.saveAs", () -> save(true, null))
                .setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, shortcut | InputEvent.SHIFT_DOWN_MASK));
        addSeparator();
        addItem("file.quit", this::confirmQuit);
    }

    private void saveCurrent() {
        if (!onHome) {
            save(false, null);
        }
    }

    void requestSave() {
        handleCommand(this::saveCurrent);
    }

    void requestQuit() {
        handleCommand(this::confirmQuit);
    }

    private Path currentPath() {
        return currentDocument == null ? null : currentDocument.getPath();
    }

    private NotebookSave latestSave() {
        NotebookSave pending = saves.latest(page.getNotebook());
        return pending != null && pending.number > activePublication ? pending : null;
    }

    private static boolean needsSave(Notebook notebook, NotebookSave pending) {
        return pending == null ? notebook.isModified() : !notebook.matchesSnapshot(pending.snapshot);
    }

    private void confirmQuit() {
        if (quitting || closing) {
            return;
        }
        cancelOpen();
        Notebook notebook = page.getNotebook();
        if (checkpoints != null && !onHome && currentDocument == null && latestSave() == null) {
            page.finishStroke();
            if (notebook.isModified() || checkpoints.owns(notebook)) {
                writeFinalDraft(notebook, true);
                return;
            }
        }
        leave(saved -> {
            if (saved || checkpoints == null || !checkpoints.owns(notebook)) {
                drainForQuit();
                return;
            }
            hideForQuit();
            watchDraft(discardDraft(notebook), failure -> showError.accept(I18n.text("file.failure",
                    I18n.text("file.discard"), I18n.text("file.notebook"), failure.getMessage())));
        });
    }

    private void writeFinalDraft(Notebook notebook, boolean exit) {
        clearDraftFailure();
        if (exit) {
            hideForQuit();
        }
        watchDraft(checkpoints.flush(notebook), failure -> {
            if (page.getNotebook() == notebook) {
                retryQuit = exit;
                failedDraft = notebook;
                checkpoints.changed();
                firePropertyChange("saveFailure", draft.getFile(), failure);
            }
        });
    }

    private void watchDraft(CompletableFuture<Void> operation, Consumer<Throwable> onFailure) {
        draftOperation = operation;
        operation.whenCompleteAsync((ignored, failure) -> {
            if (draftOperation != operation) {
                return;
            }
            draftOperation = null;
            if (failure != null) {
                if (quitting) {
                    restoreWindow();
                }
                onFailure.accept(NotebookCheckpoints.cause(failure));
            } else if (quitting) {
                drainForQuit();
            }
        }, SwingUtilities::invokeLater);
    }

    private void clearDraftFailure() {
        if (failedDraft != null) {
            failedDraft = null;
            firePropertyChange("saveFailure", draft.getFile(), null);
        }
    }

    private void hideForQuit() {
        if (!quitting) {
            stopCheckpoint();
            draftOperation = null;
            quitting = true;
            setEnabled(false);
            page.setEnabled(false);
            firePropertyChange("quitWaiting", false, true);
        }
    }

    private void restoreWindow() {
        if (draftOperation != null) {
            draftOperation = null;
            checkpoints.changed();
        }
        quitting = false;
        setEnabled(true);
        page.setEnabled(!onHome);
        firePropertyChange("quitWaiting", true, false);
    }

    private void drainForQuit() {
        hideForQuit();
        if (saves.hasFailures()) {
            retryQuit = true;
            restoreWindow();
        } else if (pendingPaths.isEmpty() && !closing) {
            closing = true;
            release(page.getNotebook());
            saves.writer.execute(() -> {
                try {
                    if (draft != null) {
                        draft.close();
                    }
                } catch (IOException failure) {
                    System.getLogger(NotebookFiles.class.getName()).log(System.Logger.Level.WARNING,
                            "Could not close notebook draft", failure);
                }
                cleanup.execute(() -> {
                    library.close();
                    SwingUtilities.invokeLater(quit);
                });
                cleanup.shutdown();
            });
            saves.writer.shutdown();
        }
    }

    private void handleCommand(Runnable action) {
        if (handlingCommand || !isEnabled()) {
            return;
        }
        handlingCommand = true;
        retryQuit = false;
        try {
            action.run();
        } finally {
            handlingCommand = false;
            scheduleRequestedOpen();
        }
    }

    private void leave(Consumer<Boolean> action) {
        if (onHome && home != null) {
            home.leave(() -> action.accept(false));
            return;
        }
        page.finishStroke();
        Notebook notebook = page.getNotebook();
        NotebookSave pending = latestSave();
        boolean recovered = pending == null && currentDocument == null && checkpoints != null && checkpoints.owns(notebook);
        if (!recovered && !needsSave(notebook, pending)) {
            if (pending != null && checkpoints != null) {
                retirePendingDraft(pending);
            }
            action.accept(pending != null);
            return;
        }
        switch (confirm.get()) {
            case SAVE -> save(false, () -> action.accept(true));
            case DISCARD -> action.accept(false);
            case CANCEL -> { }
        }
    }

    private void retirePendingDraft(NotebookSave save) {
        long mark = checkpoints.checkpointMark();
        if (mark <= save.draftMark) {
            return;
        }
        // A checkpoint taken between Save and Undo can be queued after the matching TIFF.
        saves.writer.execute(() -> {
            if (!save.written) {
                // Keep recovery until the failed publication succeeds on retry.
                save.retireThrough = mark;
                return;
            }
            discardSavedDraft(save, mark, this::reportWarning);
        });
    }

    private void discardSavedDraft(NotebookSave save, long mark, Consumer<String> warn) {
        try {
            checkpoints.discardSaved(save.owner, mark);
        } catch (IOException failure) {
            warn.accept(I18n.text("file.draftCleanupFailure", save.path().getFileName(), failure.getMessage()));
        }
    }

    private void reportWarning(String message) {
        SwingUtilities.invokeLater(() -> showError.accept(message));
    }

    void goHome(Runnable showHome) {
        handleCommand(() -> leaveForBlank(showHome));
    }

    private void leaveForBlank(Runnable proceed) {
        leave(saved -> {
            // A pending Save may finish while its successor's draft is being discarded.
            cancelOpen();
            discardThen(saved, () -> {
                replace(NotebookFactory.createBlank());
                proceed.run();
            });
        });
    }

    private JMenuItem addItem(String name, Runnable action) {
        JMenuItem item = UiText.item(name);
        item.addActionListener(event -> handleCommand(action));
        return add(item);
    }

    static Path chooseFile(Component parent, boolean save, Path folder) {
        JFileChooser chooser = folder == null ? new JFileChooser() : new JFileChooser(folder.toFile());
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter(I18n.text("file.tiff"), "tif", "tiff"));
        int result = save ? chooser.showSaveDialog(parent) : chooser.showOpenDialog(parent);
        if (result != JFileChooser.APPROVE_OPTION) {
            return null;
        }

        Path path = chooser.getSelectedFile().toPath();
        return save ? withExtension(path, "tif", "tiff") : path;
    }

    static Path chooseTemplate(Component parent) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(I18n.text("worksheet.export"));
        chooser.setFileFilter(new FileNameExtensionFilter("PNG", "png"));
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setSelectedFile(Path.of(Worksheet.KANJI.getFilename()).toFile());
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        return withExtension(chooser.getSelectedFile().toPath(), "png");
    }

    static Path withExtension(Path path, String... extensions) {
        String name = path.getFileName().toString();
        String lower = name.toLowerCase(Locale.ROOT);
        if (Arrays.stream(extensions).noneMatch(extension -> lower.endsWith("." + extension))) {
            path = path.resolveSibling(name + "." + extensions[0]);
        }
        return path;
    }

    private boolean askToReplace(Path target) {
        return JOptionPane.showConfirmDialog(page, I18n.text("file.replace", target.getFileName()),
                I18n.text("file.saveAs"), JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    private void confirmDestination(Path path, boolean recovering, Consumer<Publication> approved) {
        if (path == null) {
            return;
        }
        // A modal chooser runs a nested event loop. A first Save may have just acquired a path.
        Publication editing = recovering ? currentDocument : null;
        List<Path> pending = pendingPaths;
        run("op.save", path, () -> {
            Publication publication = Publication.inspect(path);
            Path target = publication.getPath();
            if (draft != null) {
                draft.checkDocumentPath(target);
            }
            if (editing != null && DocumentPaths.readsDestination(target, editing.getPath())) {
                throw new IOException(I18n.text("file.destinationOpen", target.getFileName()));
            }
            for (Path reserved : pending) {
                if (DocumentPaths.sameDestination(reserved, target)) {
                    throw new IOException(I18n.text("file.destinationBusy", target.getFileName()));
                }
            }
            return () -> {
                if (publication.replacesFile() && !confirmReplacement.test(target)) {
                    return;
                }
                if (recovering && editing != currentDocument) {
                    confirmDestination(path, true, approved);
                } else {
                    approved.accept(publication);
                }
            };
        }, this::handleCommand);
    }

    static Path chooseImage(Component parent) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter(I18n.text("file.images"), ImageIO.getReaderFileSuffixes()));
        return chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile().toPath() : null;
    }

    void importBackground(BackgroundLibrary library, Path path) {
        if (path == null || !isEnabled()) {
            return;
        }
        Notebook notebook = page.getNotebook();
        run("op.image", path, () -> {
            BufferedImage image = library.importImage(path);
            Path imported = library.getDirectory().resolve(path.getFileName());
            notebook.fitImagePaper(image, BackgroundLibrary.details(imported).getTitle());
            return notebook;
        }, page::showNotebook);
    }

    void useBackground(BackgroundEntry entry) {
        if (isEnabled()) {
            applyBackground(entry.getFile(), entry.getTitle(), () -> BackgroundLibrary.read(entry.getFile()));
        }
    }

    void importPaper(Path path) {
        if (path != null && isEnabled()) {
            applyBackground(path, null, () -> BackgroundLibrary.read(path));
        }
    }

    void useWorksheet(Worksheet sheet) {
        if (isEnabled()) {
            applyBackground(Path.of(sheet.getFilename()), sheet.getLabel(), sheet::read);
        }
    }

    private void applyBackground(Path path, String name, Callable<BufferedImage> load) {
        Notebook notebook = page.getNotebook();
        run("op.image", path, () -> {
            notebook.fitImagePaper(load.call(), name);
            return notebook;
        }, page::showNotebook);
    }

    void exportTemplate(Path path) {
        if (path != null && isEnabled()) {
            confirmDestination(path, false, publication -> run("op.save", publication.getPath(), () -> {
                Worksheet.KANJI.export(publication);
                return null;
            }, ignored -> {}));
        }
    }

    void adjustImage() {
        Notebook notebook = page.getNotebook();
        int index = notebook.currentIndex();
        if (!isEnabled() || notebook.paper(index) != Paper.IMAGE) {
            return;
        }
        run("op.background", currentPath(), () -> notebook.readOriginal(index), original -> {
            ImagePlacement initial = notebook.placement(index);
            ImagePlacement selected = ImageAdjustment.choose(page, original, notebook.getPage(), initial);
            if (selected != null && !selected.equals(initial)) {
                run("op.adjust", currentPath(), () -> {
                    notebook.adjustImage(original, selected);
                    return notebook;
                }, page::showNotebook);
            }
        });
    }

    void appendImage(Path path) {
        if (path == null || !isEnabled()) {
            return;
        }
        Notebook notebook = page.getNotebook();
        run("op.create", path, () -> {
            notebook.appendImage(BackgroundLibrary.read(path));
            return notebook;
        }, page::showNotebook);
    }

    boolean hasRequestedFiles() {
        return !requestedFiles.isEmpty();
    }

    void requestOpen(Path path) {
        requestedFiles.addLast(path);
        scheduleRequestedOpen();
    }

    private void scheduleRequestedOpen() {
        if (!requestedFiles.isEmpty() && isEnabled() && !handlingCommand) {
            SwingUtilities.invokeLater(() -> {
                if (!requestedFiles.isEmpty()) {
                    handleCommand(() -> open(requestedFiles.removeFirst()));
                }
            });
        }
    }

    void open(Path path) {
        if (path == null || !isEnabled()) {
            return;
        }
        cancelOpen();
        long request = openRequest;
        leave(saved -> {
            waitingToOpen = true;
            waitToOpen(path, request, saved);
        });
    }

    private boolean canOpen(long request) {
        return request == openRequest && !quitting && !closing && !page.gestureActive();
    }

    private void waitToOpen(Path path, long request, boolean saved) {
        if (!canOpen(request)) {
            return;
        }
        if (editingOnWorker) {
            whenDocumentIdle(() -> waitToOpen(path, request, saved));
            return;
        }
        List<Path> pending = pendingPaths;
        if (pending.isEmpty()) {
            readDocument(path, request, saved);
            return;
        }
        CompletableFuture<Path> match = CompletableFuture.supplyAsync(() -> DocumentPaths.pendingDestination(pending, path));
        match.thenAcceptAsync(target -> {
            if (!canOpen(request)) {
                return;
            }
            if (editingOnWorker || pendingPaths != pending) {
                waitToOpen(path, request, saved);
            } else if (target == null) {
                readDocument(path, request, saved);
            } else {
                saves.publication(target).thenRunAsync(() -> waitToOpen(path, request, saved), SwingUtilities::invokeLater);
            }
        }, SwingUtilities::invokeLater);
    }

    private void readDocument(Path path, long request, boolean saved) {
        waitingToOpen = false;
        Notebook previous = page.getNotebook();
        boolean discard = !saved && checkpoints != null && checkpoints.owns(previous);
        run("op.open", path, () -> {
            Publication publication = Publication.inspect(path);
            Notebook opened = NotebookDocuments.open(publication.getPath(), draft, papers, library.getStore());
            try {
                if (discard) {
                    discardDraft(previous).join();
                }
                return () -> {
                    if (canOpen(request)) {
                        showDocument(publication, opened);
                    } else {
                        release(opened);
                    }
                };
            } catch (RuntimeException failure) {
                opened.close();
                throw failure;
            }
        }, Runnable::run);
        firePropertyChange("documentOpening", null, path);
    }

    private void showDocument(Publication publication, Notebook notebook) {
        replace(notebook);
        stopCheckpoint();
        currentDocument = publication;
        firePropertyChange("documentOpened", null, new NotebookDocument(currentPath(), notebook.getId()));
    }

    private void replace(Notebook notebook) {
        Notebook previous = page.getNotebook();
        clearDraftFailure();
        currentDocument = null;
        activePublication = 0;
        retryQuit = false;
        page.showNotebook(notebook);
        firePropertyChange("notebookReplaced", previous, notebook);
        release(previous);
    }

    void release(Notebook notebook) {
        cleanup.execute(notebook::close);
    }

    void release(ThumbnailLoader loader) {
        cleanup.execute(loader::close);
    }

    void selectPage(int index) {
        Notebook notebook = page.getNotebook();
        if (isEnabled() && index >= 0 && index != notebook.currentIndex()) {
            run("op.load", currentPath(), () -> {
                notebook.select(index);
                return notebook;
            }, selected -> page.showNotebook(selected, false));
        }
    }

    void movePage(int from, int to) {
        if (!isEnabled() || !page.isEnabled() || from == to) {
            return;
        }
        page.finishStroke();
        pageMoved(page.getNotebook().movePage(from, to));
    }

    private void pageMoved(PageMove move) {
        edited();
        page.updateHistory();
        page.repaint();
        firePropertyChange("pageMoved", null, move);
    }

    void deletePage(int index) {
        Notebook notebook = page.getNotebook();
        if (isEnabled() && notebook.pageCount() > 1) {
            run("page.delete", currentPath(), () -> {
                notebook.deletePage(index);
                return notebook;
            }, page::showNotebook);
        }
    }

    void appendPage() {
        appendPage(false);
    }

    void appendSizedPage(SheetSize size) {
        if (size != null && isEnabled()) {
            Notebook notebook = page.getNotebook();
            run("op.append", currentPath(), () -> {
                notebook.append(size);
                return notebook;
            }, page::showNotebook);
        }
    }

    void appendPage(boolean samePaper) {
        Notebook notebook = page.getNotebook();
        if (isEnabled()) {
            run("op.append", currentPath(), () -> {
                if (samePaper) {
                    notebook.appendWithSamePaper();
                } else {
                    notebook.append();
                }
                return notebook;
            }, page::showNotebook);
        }
    }

    void changePaper(Paper preset) {
        Notebook notebook = page.getNotebook();
        int index = notebook.currentIndex();
        if (!isEnabled() || preset == notebook.paper(index)) {
            return;
        }
        run("op.background", currentPath(), () -> {
            notebook.setPaper(index, preset);
            return notebook;
        }, page::showNotebook);
    }

    void applyPaperToNotebook() {
        if (isEnabled()) {
            Notebook notebook = page.getNotebook();
            notebook.applyPaper(notebook.paper(notebook.currentIndex()));
            page.firePropertyChange("notebookPaper", false, true);
            page.showNotebook(notebook);
        }
    }

    private void save(boolean copy, Runnable afterSave) {
        if (!copy) {
            NotebookSave pending = latestSave();
            Publication current = pending == null ? currentDocument : pending.publication;
            if (current != null) {
                saveTo(current, pending, afterSave, false);
                return;
            }
        }
        chooseDestination(false, publication -> saveTo(publication, latestSave(), afterSave, copy));
    }

    private void chooseDestination(boolean recovering, Consumer<Publication> approved) {
        if (chooseSave != null) {
            confirmDestination(chooseSave.get(), recovering, approved);
            return;
        }
        run("file.save", null, () -> {
            Path folder = NotebookFolder.selected(profile.getPreferences());
            try {
                Files.createDirectories(folder);
                return folder;
            } catch (IOException failure) {
                return null;
            }
        }, folder -> handleCommand(() -> {
            if (folder == null) {
                showError.accept(I18n.text("settings.unavailable"));
            }
            confirmDestination(chooseFile(page, true, folder), recovering, approved);
        }));
    }

    private void saveTo(Publication publication, NotebookSave prior, Runnable afterSave, boolean copy) {
        Path target = publication.getPath();
        if (isDraftPath(target)) {
            showError.accept(I18n.text("draft.reserved"));
            return;
        }
        boolean continuation = prior != null && prior.publication == publication;
        if (!continuation && saves.reserved(target)) {
            showError.accept(I18n.text("file.destinationBusy", target.getFileName()));
            return;
        }
        if (afterSave != null) {
            page.finishStroke();
        }
        Notebook notebook = page.getNotebook();
        long draftMark = checkpoints == null ? 0 : checkpoints.checkpointMark();
        if (!continuation || !prior.covers(draftMark)) {
            long inkBytes = RasterImages.pixelBytes(notebook.getPage());
            if (inkBytes > saves.inkBudget) {
                showError.accept(I18n.text("file.savePageTooLarge"));
                return;
            }
            if (!saves.fits(inkBytes)) {
                showError.accept(I18n.text("file.saveQueueFull"));
                return;
            }
            Notebook snapshot;
            try {
                snapshot = page.snapshotForSave();
            } catch (OutOfMemoryError failure) {
                showError.accept(I18n.text("file.saveMemory"));
                return;
            }
            if (copy) {
                snapshot.setId(UUID.randomUUID());
            } else if (prior != null) {
                snapshot.setId(prior.snapshot.getId());
            }
            saves.add(new NotebookSave(++saveNumber, draftMark, notebook, snapshot, publication, inkBytes));
        }
        stopCheckpoint();
        if (afterSave != null) {
            afterSave.run();
        }
    }

    List<String> writeDocument(NotebookSave save) throws IOException {
        Path target = save.path();
        Notebook snapshot = save.snapshot;
        if (draft != null) {
            draft.checkDocumentPath(target);
        }
        NotebookDocuments.save(snapshot, save.publication);
        List<String> warnings = new ArrayList<>();
        try {
            library.getStore().savePage(snapshot.getId(), snapshot.currentIndex());
        } catch (IOException failure) {
            warnings.add(I18n.text("file.positionFailure", target.getFileName(), failure.getMessage()));
        }
        if (draft != null) {
            discardSavedDraft(save, save.draftLimit(), warnings::add);
        }
        return warnings;
    }

    void saved(NotebookSave save, List<String> warnings) {
        boolean active = !onHome && page.getNotebook() == save.owner && save.number > activePublication;
        boolean changedPath = active && (currentDocument == null || !save.targets(currentPath()));
        if (active) {
            activePublication = save.number;
            save.owner.acceptSavedSnapshot(save.snapshot, cleanup);
            currentDocument = save.publication;
            if (checkpoints != null && save.owner.matchesSnapshot(save.snapshot)) {
                if (failedDraft == save.owner) {
                    clearDraftFailure();
                }
                // A failed Save can acquire a draft while Open waits for its retry.
                // A later queued revision may still replace this one on disk.
                if (checkpoints.owns(save.owner) && latestSave() == null) {
                    stopCheckpoint();
                    retirePendingDraft(save);
                }
            }
        }
        firePropertyChange(changedPath ? "documentOpened" : "documentSaved", null,
                new NotebookDocument(save.path(), save.snapshot.getId()));
        if (!warnings.isEmpty()) {
            showError.accept(String.join("\n", warnings));
        }
    }

    void pendingChanged() {
        pendingPaths = saves.paths();
        // Path.equals folds case on Windows, even in case-sensitive directories.
        firePropertyChange("pendingSaves", null, pendingPaths);
        if (quitting && draftOperation == null && pendingPaths.isEmpty()) {
            drainForQuit();
        }
    }

    void saveFailed(NotebookSave save, Throwable failure) {
        if (quitting) {
            restoreWindow();
            retryQuit = true;
        }
        if (!onHome && page.getNotebook() == save.owner && checkpoints != null) {
            checkpoints.changed();
        }
        firePropertyChange("saveFailure", save.path(), NotebookCheckpoints.cause(failure));
    }

    boolean canSaveElsewhere(Path path) {
        return saves.failedElsewhere(path, page.getNotebook());
    }

    void saveElsewhere(Path path) {
        if (!canSaveElsewhere(path)) {
            return;
        }
        handleCommand(() -> chooseDestination(true, destination -> {
            if (canSaveElsewhere(path)) {
                cancelWaitingOpen();
                firePropertyChange("saveFailure", path, null);
                saves.redirect(path, destination);
            }
        }));
    }

    private boolean isDraftPath(Path path) {
        return draft != null && path.toString().equals(draft.getFile().toString());
    }

    void retrySave(Path path) {
        if (!isEnabled() || handlingCommand || quitting || closing) {
            return;
        }
        if (failedDraft != null && isDraftPath(path)) {
            if (failedDraft != page.getNotebook() || currentDocument != null && !failedDraft.isModified()) {
                clearDraftFailure();
                return;
            }
            NotebookSave pending = latestSave();
            if (pending != null && failedDraft.matchesSnapshot(pending.snapshot)) {
                return;
            }
            writeFinalDraft(failedDraft, retryQuit);
            return;
        }
        if (saves.failed(path)) {
            firePropertyChange("saveFailure", path, null);
            saves.retry(path);
            if (retryQuit) {
                retryQuit = false;
                confirmQuit();
            }
        }
    }

    void discardFailedSave(Path path) {
        if (!isEnabled() || handlingCommand || quitting || closing) {
            return;
        }
        if (failedDraft != null && isDraftPath(path)) {
            clearDraftFailure();
            retryQuit = false;
            return;
        }
        if (saves.failed(path)) {
            retryQuit = false;
            firePropertyChange("saveFailure", path, null);
            saves.discard(path);
        }
    }

    void releaseDiscarded(NotebookSave save) {
        boolean detached = page.getNotebook() != save.owner;
        boolean removeDraft = detached && checkpoints != null && !saves.hasOwner(save.owner);
        saves.writer.execute(() -> {
            try (Notebook snapshot = save.snapshot) {
                if (removeDraft) {
                    discardSavedDraft(save, save.draftLimit(), this::reportWarning);
                }
            }
        });
    }

    void whenDocumentIdle(Runnable publication) {
        if (editingOnWorker) {
            publications.addLast(publication);
        } else {
            publication.run();
        }
    }

    private <T> void run(String operation, Path path, Callable<T> task, Consumer<T> success) {
        setEnabled(false);
        page.setEnabled(false);
        editingOnWorker = true;
        new SwingTask<>(task, finished -> {
            editingOnWorker = false;
            finishTask(operation, path, finished, success);
            while (!editingOnWorker && !publications.isEmpty()) {
                publications.removeFirst().run();
            }
        }).execute();
    }

    private <T> void finishTask(String operation, Path path, Future<T> task, Consumer<T> success) {
        T result;
        try {
            result = task.get();
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause();
            System.getLogger(NotebookFiles.class.getName()).log(System.Logger.Level.DEBUG,
                    "Could not complete " + operation, cause);
            showError.accept(I18n.text("file.failure", I18n.text(operation),
                    path == null ? I18n.text("file.notebook") : path.getFileName(),
                    cause.getMessage()));
            return;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            showError.accept(I18n.text("file.interrupted"));
            return;
        } finally {
            page.setEnabled(!onHome);
            setEnabled(true);
            scheduleRequestedOpen();
        }
        success.accept(result);
    }
}
