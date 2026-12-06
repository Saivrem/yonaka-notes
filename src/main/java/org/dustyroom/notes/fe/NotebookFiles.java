package org.dustyroom.notes.fe;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.fe.i18n.UiText;
import java.awt.Component;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.dustyroom.notes.be.models.ImagePlacement;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.SheetSize;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.be.persistence.NotebookProfile;
import org.dustyroom.notes.be.services.NotebookDocuments;
import java.util.concurrent.CompletionException;
import java.nio.file.Files;
import org.dustyroom.notes.be.persistence.NotebookDraft;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Arrays;
import java.util.Deque;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import org.dustyroom.notes.be.io.Worksheet;
import org.dustyroom.notes.be.persistence.BackgroundEntry;
import org.dustyroom.notes.be.persistence.BackgroundLibrary;
import org.dustyroom.notes.be.services.NotebookFactory;

final class NotebookFiles extends JMenu {
    final NotebookLibrary library;
    private final PageCanvas page;
    private final Supplier<Path> chooseSave;
    private final Consumer<String> showError;

    private final Supplier<SaveDecision> confirm;
    private final Runnable quit;
    private final ExecutorService cleanup = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("notebook-cleanup").factory());
    private boolean handlingCommand;
    private final Deque<Path> requestedFiles = new ArrayDeque<>();
    final NotebookProfile profile;
    final PaperStore papers;
    private Path currentPath;
    private HomePanel home;
    private Throwable libraryFailure;
    private boolean onHome;

    private NotebookDraft draft;
    private boolean hasDraft;
    private CompletableFuture<Void> draftWrite = CompletableFuture.completedFuture(null);
    private final Timer checkpoint = new Timer(1200, event -> checkpoint());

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
        addPropertyChangeListener("enabled", event -> reset.setEnabled(isEnabled()));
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
        checkpoint.setRepeats(false);
        page.addPropertyChangeListener("ink", event -> scheduleCheckpoint());
        page.addPropertyChangeListener("page", event -> {
            if (Boolean.TRUE.equals(event.getNewValue())) {
                scheduleCheckpoint();
            }
        });
        setEnabled(false);
        page.setEnabled(false);
        CompletableFuture<Notebook> result = launch.getResult();
        result.whenCompleteAsync((ignored, failure) -> {
            Path path = launch.getPath();
            try {
                finishTask("op.open", path, result, notebook -> {
                    if (notebook != null) {
                        hasDraft = path == null;
                        showDocument(path, notebook);
                    }
                });
            } finally {
                settled.run();
            }
        }, SwingUtilities::invokeLater);
    }

    private void scheduleCheckpoint() {
        if (draft != null && !onHome && currentPath == null) {
            checkpoint.restart();
        }
    }

    private void checkpoint() {
        if (onHome || currentPath != null) {
            return;
        }
        if (!draftWrite.isDone() || !isEnabled() || handlingCommand || page.gestureActive()) {
            checkpoint.restart();
            return;
        }
        Notebook notebook = page.getNotebook();
        if (!notebook.isModified() && !hasDraft) {
            return;
        }
        Notebook snapshot = notebook.snapshot();
        boolean previousDraft = hasDraft;
        hasDraft = true;
        draftWrite = CompletableFuture.runAsync(() -> {
            try (snapshot) {
                draft.write(snapshot, null);
            } catch (IOException failure) {
                throw new CompletionException(failure);
            }
        }, cleanup);
        CompletableFuture<Void> writing = draftWrite;
        writing.whenCompleteAsync((ignored, failure) -> {
            if (failure != null && draftWrite == writing && page.getNotebook() == notebook && currentPath == null) {
                hasDraft = previousDraft;
                showError.accept(I18n.text("file.failure", I18n.text("op.save"),
                        I18n.text("file.notebook"), failure.getCause().getMessage()));
            }
        }, SwingUtilities::invokeLater);
    }

    // Only document lifecycle operations wait, on their file worker, before replacing draft files.
    private void awaitDraftWrite() {
        draftWrite.handle((ignored, failure) -> null).join();
    }

    private void discardThen(Runnable proceed) {
        checkpoint.stop();
        if (!hasDraft) {
            proceed.run();
            return;
        }
        run("file.discard", null, () -> {
            awaitDraftWrite();
            draft.discard();
            return true;
        }, ignored -> {
            hasDraft = false;
            proceed.run();
        });
    }

    void setOnHome(boolean value) {
        onHome = value;
        page.setEnabled(!value);
        getItem(2).setEnabled(!value);
        getItem(3).setEnabled(!value);
    }

    NotebookFiles(PageCanvas page, NotebookProfile profile, NotebookLibrary library, Supplier<Path> chooseOpen, Supplier<Path> chooseSave, Consumer<String> showError,
                  Supplier<SaveDecision> confirm, Runnable quit) {
        UiText.text(this, "menu.file");
        this.page = page;
        this.profile = profile;
        this.papers = profile.papers();
        this.library = library;
        this.chooseSave = chooseSave;
        this.showError = showError;
        this.confirm = confirm;
        this.quit = quit;
        page.addPropertyChangeListener("historyNavigation", event -> {
            if (!isEnabled()) {
                return;
            }
            boolean forward = Boolean.TRUE.equals(event.getNewValue());
            Notebook notebook = page.getNotebook();
            run(forward ? "edit.redo" : "edit.undo", currentPath, () -> {
                if (forward) {
                    notebook.redo();
                } else {
                    notebook.undo();
                }
                return notebook;
            }, page::showNotebook);
        });

        int shortcut = NotebookWindow.menuShortcutMask();
        addItem("file.new", () -> leave(() -> discardThen(() -> {
            replace(NotebookFactory.createBlank());
            currentPath = null;
            firePropertyChange("documentOpened", null, new NotebookDocument(null, page.getNotebook().getId()));
        }))).setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_N, shortcut));
        addItem("file.open", () -> open(chooseOpen.get()))
                .setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O, shortcut));
        addItem("file.save", this::saveCurrent)
                .setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, shortcut));
        addItem("file.saveAs", () -> save(null, null, true))
                .setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, shortcut | InputEvent.SHIFT_DOWN_MASK));
        addSeparator();
        addItem("file.quit", this::confirmQuit);
    }

    private void saveCurrent() {
        if (!onHome) {
            save(currentPath, null);
        }
    }

    void requestSave() {
        handleCommand(this::saveCurrent);
    }

    void requestQuit() {
        handleCommand(this::confirmQuit);
    }

    private void confirmQuit() {
        if (draft != null && !onHome && currentPath == null) {
            page.finishStroke();
            checkpoint.stop();
            if (page.getNotebook().isModified() || hasDraft) {
                Notebook notebook = page.getNotebook();
                run("op.save", null, () -> {
                    awaitDraftWrite();
                    draft.write(notebook, null);
                    draft.close();
                    return true;
                }, ignored -> finishQuit());
                return;
            }
        }
        leave(this::finishQuit);
    }

    private void finishQuit() {
        checkpoint.stop();
        setEnabled(false);
        page.setEnabled(false);
        release(page.getNotebook());
        cleanup.execute(() -> {
            library.close();
            SwingUtilities.invokeLater(quit);
        });
        cleanup.shutdown();
    }

    private void handleCommand(Runnable action) {
        if (handlingCommand || !isEnabled()) {
            return;
        }
        handlingCommand = true;
        try {
            action.run();
        } finally {
            handlingCommand = false;
            scheduleRequestedOpen();
        }
    }

    private void leave(Runnable action) {
        if (onHome && home != null) {
            home.leave(action);
            return;
        }
        page.finishStroke();
        if (!page.getNotebook().isModified() && !hasDraft) {
            action.run();
            return;
        }

        switch (confirm.get()) {
            case SAVE -> save(currentPath, action);
            case DISCARD -> action.run();
            case CANCEL -> { }
        }
    }

    void goHome(Runnable showHome) {
        handleCommand(() -> leave(() -> discardThen(() -> {
            replace(NotebookFactory.createBlank());
            currentPath = null;
            showHome.run();
        })));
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

    private void confirmDestination(Path path, Consumer<Path> approved) {
        if (path == null) {
            return;
        }
        run("op.save", path, () -> Files.notExists(path), absent -> handleCommand(() -> {
            if (absent || JOptionPane.showConfirmDialog(page, I18n.text("file.replace", path.getFileName()),
                    I18n.text("file.saveAs"), JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                approved.accept(path);
            }
        }));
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
            confirmDestination(path, target -> run("op.save", target, () -> {
                Worksheet.KANJI.export(target);
                return target;
            }, ignored -> {}));
        }
    }

    void adjustImage() {
        Notebook notebook = page.getNotebook();
        int index = notebook.currentIndex();
        if (!isEnabled() || notebook.paper(index) != Paper.IMAGE) {
            return;
        }
        run("op.background", currentPath, () -> notebook.readOriginal(index), original -> {
            ImagePlacement initial = notebook.placement(index);
            ImagePlacement selected = ImageAdjustment.choose(page, original, notebook.getPage(), initial);
            if (selected != null && !selected.equals(initial)) {
                run("op.adjust", currentPath, () -> {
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
        if (path != null && isEnabled()) {
            leave(() -> {
                run("op.open", path, () -> {
                    Notebook opened = NotebookDocuments.open(path, draft, papers, library.getStore());
                    try {
                        if (hasDraft) {
                            awaitDraftWrite();
                            draft.discard();
                        }
                        return opened;
                    } catch (IOException failure) {
                        opened.close();
                        throw failure;
                    }
                }, notebook -> {
                    hasDraft = false;
                    showDocument(path, notebook);
                });
                firePropertyChange("documentOpening", null, path);
            });
        }
    }

    private void showDocument(Path path, Notebook notebook) {
        replace(notebook);
        checkpoint.stop();
        currentPath = path;
        firePropertyChange("documentOpened", null, new NotebookDocument(path, notebook.getId()));
    }

    private void replace(Notebook notebook) {
        Notebook previous = page.getNotebook();
        page.showNotebook(notebook);
        release(previous);
    }

    private void release(Notebook notebook) {
        cleanup.execute(notebook::close);
    }

    void selectPage(int index) {
        Notebook notebook = page.getNotebook();
        if (isEnabled() && index >= 0 && index != notebook.currentIndex()) {
            run("op.load", currentPath, () -> {
                notebook.select(index);
                return notebook;
            }, selected -> page.showNotebook(selected, false));
        }
    }

    void deletePage(int index) {
        Notebook notebook = page.getNotebook();
        if (isEnabled() && notebook.pageCount() > 1) {
            run("page.delete", currentPath, () -> {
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
            run("op.append", currentPath, () -> {
                notebook.append(size);
                return notebook;
            }, page::showNotebook);
        }
    }

    void appendPage(boolean samePaper) {
        Notebook notebook = page.getNotebook();
        if (isEnabled()) {
            run("op.append", currentPath, () -> {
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
        run("op.background", currentPath, () -> {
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

    private void save(Path current, Runnable afterSave) {
        save(current, afterSave, false);
    }

    private void save(Path current, Runnable afterSave, boolean copy) {
        if (current == null && chooseSave == null) {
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
                confirmDestination(chooseFile(page, true, folder), target -> saveTo(target, afterSave, copy));
            }));
            return;
        }
        saveTo(current == null ? chooseSave.get() : current, afterSave, copy);
    }

    private void saveTo(Path target, Runnable afterSave, boolean copy) {
        if (target == null) {
            return;
        }

        if (afterSave != null) {
            page.finishStroke();
        }
        Notebook notebook = page.getNotebook();
        Notebook snapshot = page.snapshotForSave();
        setEnabled(false);
        // Save-and-leave already has a confirmed destination for the user's work.
        if (afterSave != null) {
            page.setEnabled(false);
        }
        boolean newPath = !target.equals(currentPath);
        new SwingTask<>(() -> writeDocument(snapshot, target, copy), finished -> {
            finishTask("op.save", target, finished, () -> {
                notebook.acceptSavedSnapshot(snapshot, cleanup);
                checkpoint.stop();
                hasDraft = false;
                currentPath = target;
            }, () -> release(snapshot), warnings -> {
                firePropertyChange(newPath ? "documentOpened" : "documentSaved", null,
                        new NotebookDocument(target, notebook.getId()));
                if (!warnings.isEmpty()) {
                    showError.accept(String.join("\n", warnings));
                }
                if (afterSave != null) {
                    afterSave.run();
                }
            });
        }).execute();
    }

    private List<String> writeDocument(Notebook snapshot, Path target, boolean copy) throws IOException {
        if (draft != null) {
            draft.checkDocumentPath(target);
        }
        NotebookDocuments.save(snapshot, target, copy);
        List<String> warnings = new ArrayList<>();
        try {
            library.getStore().savePage(snapshot.getId(), snapshot.currentIndex());
        } catch (IOException failure) {
            warnings.add(I18n.text("file.positionFailure", target.getFileName(), failure.getMessage()));
        }
        if (draft != null) {
            try {
                awaitDraftWrite();
                draft.discard();
            } catch (IOException failure) {
                warnings.add(I18n.text("file.draftCleanupFailure", target.getFileName(), failure.getMessage()));
            }
        }
        return warnings;
    }

    private <T> void run(String operation, Path path, Callable<T> task, Consumer<T> success) {
        setEnabled(false);
        page.setEnabled(false);
        new SwingTask<>(task, finished -> finishTask(operation, path, finished, success)).execute();
    }

    private <T> void finishTask(String operation, Path path, Future<T> task, Consumer<T> success) {
        finishTask(operation, path, task, () -> {}, () -> {}, success);
    }

    private <T> void finishTask(String operation, Path path, Future<T> task, Runnable beforeUnlock, Runnable settled, Consumer<T> success) {
        T result;
        try {
            result = task.get();
            beforeUnlock.run();
        } catch (ExecutionException exception) {
            showError.accept(I18n.text("file.failure", I18n.text(operation),
                    path == null ? I18n.text("file.notebook") : path.getFileName(),
                    exception.getCause().getMessage()));
            return;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            showError.accept(I18n.text("file.interrupted"));
            return;
        } finally {
            settled.run();
            page.setEnabled(!onHome);
            setEnabled(true);
            scheduleRequestedOpen();
        }
        success.accept(result);
    }
}
