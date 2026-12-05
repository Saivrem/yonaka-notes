package org.dustyroom.notes.fe;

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
import org.dustyroom.notes.be.persistence.RecentNotebooks;
import org.dustyroom.notes.be.services.NotebookDocuments;
import java.nio.file.Files;
import org.dustyroom.notes.be.persistence.NotebookDraft;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Arrays;
import java.util.Deque;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.io.Worksheet;
import org.dustyroom.notes.be.persistence.BackgroundLibrary;
import org.dustyroom.notes.be.services.NotebookFactory;

final class NotebookFiles extends JMenu {
    final RecentNotebooks recent;
    private final PageCanvas page;
    private final Supplier<Path> chooseSave;
    private final Consumer<String> showError;
    record Document(Path path, UUID id) {}

    enum Decision { SAVE, DISCARD, CANCEL }

    private final Supplier<Decision> confirm;
    private final Runnable quit;
    private final ExecutorService cleanup = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("notebook-cleanup").factory());
    private boolean handlingCommand;
    private final Deque<Path> requestedFiles = new ArrayDeque<>();
    final NotebookProfile profile;
    final PaperStore papers;
    private Path currentPath;
    private HomePanel home;
    private boolean onHome;

    private NotebookDraft draft;
    private boolean hasDraft;
    private boolean checkpointing;
    private boolean quitAfterCheckpoint;
    private final Timer checkpoint = new Timer(1200, event -> checkpoint());

    void startDraft(NotebookDraft storage) {
        draft = storage;
        checkpoint.setRepeats(false);
        page.addPropertyChangeListener("ink", event -> scheduleCheckpoint());
        page.addPropertyChangeListener("page", event -> scheduleCheckpoint());
        run("op.open", null, storage::restore, notebook -> {
            if (notebook != null) {
                replace(notebook);
                hasDraft = true;
                firePropertyChange("documentOpened", null, new Document(null, notebook.id()));
            }
        });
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
        if (!isEnabled() || handlingCommand || page.gestureActive()) {
            checkpoint.restart();
            return;
        }
        Notebook notebook = page.notebook();
        if (!notebook.isModified() && !hasDraft) {
            return;
        }
        // Page navigation and file commands wait for the encoder. Pen input continues on the live raster.
        BufferedImage ink = notebook.page();
        BufferedImage snapshot = new BufferedImage(ink.getColorModel(), ink.copyData(null), ink.isAlphaPremultiplied(), null);
        checkpointing = true;
        run("op.save", null, () -> {
            draft.write(notebook, snapshot);
            return notebook;
        }, ignored -> hasDraft = true);
    }

    private void discardThen(Runnable proceed) {
        checkpoint.stop();
        if (!hasDraft) {
            proceed.run();
            return;
        }
        run("file.discard", null, () -> {
            draft.discard();
            return true;
        }, ignored -> {
            hasDraft = false;
            proceed.run();
        });
    }

    void attachHome(HomePanel panel) {
        home = panel;
    }

    void setOnHome(boolean value) {
        onHome = value;
        page.setEnabled(!value);
        getItem(2).setEnabled(!value);
        getItem(3).setEnabled(!value);
    }


    NotebookFiles(PageCanvas page, NotebookProfile profile, RecentNotebooks recent, Supplier<Path> chooseOpen, Supplier<Path> chooseSave, Consumer<String> showError,
                  Supplier<Decision> confirm, Runnable quit) {
        UiText.text(this, "menu.file");
        this.page = page;
        this.profile = profile;
        this.papers = profile.papers();
        this.recent = recent;
        this.chooseSave = chooseSave;
        this.showError = showError;
        this.confirm = confirm;
        this.quit = quit;
        page.addPropertyChangeListener("historyNavigation", event -> {
            if (!isEnabled()) {
                return;
            }
            boolean forward = Boolean.TRUE.equals(event.getNewValue());
            Notebook notebook = page.notebook();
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
            firePropertyChange("documentOpened", null, new Document(null, page.notebook().id()));
        }))).setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_N, shortcut));
        addItem("file.open", () -> open(chooseOpen.get()))
                .setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_O, shortcut));
        addItem("file.save", () -> save(currentPath, null))
                .setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, shortcut));
        addItem("file.saveAs", () -> save(null, null, true))
                .setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, shortcut | InputEvent.SHIFT_DOWN_MASK));
        addSeparator();
        addItem("file.quit", this::confirmQuit);
    }

    void requestQuit() {
        if (checkpointing) {
            quitAfterCheckpoint = true;
        } else {
            handleCommand(this::confirmQuit);
        }
    }

    private void confirmQuit() {
        if (draft != null && !onHome && currentPath == null) {
            page.finishStroke();
            checkpoint.stop();
            if (page.notebook().isModified() || hasDraft) {
                Notebook notebook = page.notebook();
                run("op.save", null, () -> {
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
        release(page.notebook());
        cleanup.execute(() -> {
            if (home != null) {
                home.close();
            }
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
        if (onHome) {
            home.leave(action);
            return;
        }
        page.finishStroke();
        if (!page.notebook().isModified() && !hasDraft) {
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
        chooser.setSelectedFile(Path.of(Worksheet.KANJI.filename()).toFile());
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
        Notebook notebook = page.notebook();
        run("op.image", path, () -> {
            BufferedImage image = library.importImage(path);
            Path imported = library.directory().resolve(path.getFileName());
            notebook.fitImagePaper(image, BackgroundLibrary.details(imported).title());
            return notebook;
        }, page::showNotebook);
    }

    void useBackground(BackgroundLibrary.Entry entry) {
        if (isEnabled()) {
            applyBackground(entry.file(), entry.title(), () -> BackgroundLibrary.read(entry.file()));
        }
    }

    void importPaper(Path path) {
        if (path != null && isEnabled()) {
            applyBackground(path, null, () -> BackgroundLibrary.read(path));
        }
    }

    void useWorksheet(Worksheet sheet) {
        if (isEnabled()) {
            applyBackground(Path.of(sheet.filename()), sheet.label(), sheet::read);
        }
    }

    private void applyBackground(Path path, String name, Callable<BufferedImage> load) {
        Notebook notebook = page.notebook();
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
        Notebook notebook = page.notebook();
        int index = notebook.currentIndex();
        if (!isEnabled() || notebook.paper(index) != Paper.IMAGE) {
            return;
        }
        run("op.background", currentPath, () -> notebook.readOriginal(index), original -> {
            ImagePlacement initial = notebook.placement(index);
            ImagePlacement selected = ImageAdjustment.choose(page, original, notebook.page(), initial);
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
        Notebook notebook = page.notebook();
        run("op.create", path, () -> {
            notebook.appendImage(BackgroundLibrary.read(path));
            return notebook;
        }, page::showNotebook);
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
            leave(() -> run("op.open", path, () -> {
                checkDocumentPath(path);
                Notebook opened = TiffReader.open(path, papers);
                try {
                    restorePosition(opened);
                    if (hasDraft) {
                        draft.discard();
                    }
                    return opened;
                } catch (IOException failure) {
                    opened.close();
                    throw failure;
                }
            }, notebook -> {
                hasDraft = false;
                checkpoint.stop();
                replace(notebook);
                currentPath = path;
                firePropertyChange("documentOpened", null, new Document(path, notebook.id()));
            }));
        }
    }

    private void restorePosition(Notebook notebook) throws IOException {
        int savedPage;
        try {
            savedPage = recent.savedPage(notebook.id());
        } catch (IOException failure) {
            System.getLogger(NotebookFiles.class.getName()).log(System.Logger.Level.WARNING,
                    "Could not read the saved notebook position", failure);
            return;
        }

        int index = Math.clamp(savedPage, 0, notebook.pageCount() - 1);
        if (index != notebook.currentIndex()) {
            notebook.select(index);
        }
    }

    private void replace(Notebook notebook) {
        Notebook previous = page.notebook();
        page.showNotebook(notebook);
        release(previous);
    }

    private void release(Notebook notebook) {
        cleanup.execute(notebook::close);
    }

    void selectPage(int index) {
        Notebook notebook = page.notebook();
        if (isEnabled() && index >= 0 && index != notebook.currentIndex()) {
            run("op.load", currentPath, () -> {
                notebook.select(index);
                return notebook;
            }, page::showNotebook);
        }
    }

    void deletePage(int index) {
        Notebook notebook = page.notebook();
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
            Notebook notebook = page.notebook();
            run("op.append", currentPath, () -> {
                notebook.append(size);
                return notebook;
            }, page::showNotebook);
        }
    }

    void appendPage(boolean samePaper) {
        Notebook notebook = page.notebook();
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
        Notebook notebook = page.notebook();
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
            Notebook notebook = page.notebook();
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
                Path folder = NotebookFolder.selected(profile.preferences());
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

        Notebook notebook = page.notebook();
        run("op.save", target, () -> {
            checkDocumentPath(target);
            NotebookDocuments.save(notebook, target, copy);
            List<String> warnings = new ArrayList<>();
            try {
                recent.savePage(notebook.id(), notebook.currentIndex());
            } catch (IOException failure) {
                warnings.add(I18n.text("file.positionFailure", target.getFileName(), failure.getMessage()));
            }
            if (draft != null) {
                try {
                    draft.discard();
                } catch (IOException failure) {
                    warnings.add(I18n.text("file.draftCleanupFailure", target.getFileName(), failure.getMessage()));
                }
            }
            return warnings;
        }, warnings -> {
            checkpoint.stop();
            hasDraft = false;
            boolean newPath = !target.equals(currentPath);
            currentPath = target;
            firePropertyChange(newPath ? "documentOpened" : "documentSaved", null, new Document(target, notebook.id()));
            if (!warnings.isEmpty()) {
                showError.accept(String.join("\n", warnings));
            }
            if (afterSave != null) {
                afterSave.run();
            }
        });
    }

    private void checkDocumentPath(Path path) throws IOException {
        if (draft != null && draft.reserved(path)) {
            throw new IOException(I18n.text("draft.reserved"));
        }
    }

    private <T> void run(String operation, Path path, Callable<T> task, Consumer<T> success) {
        setEnabled(false);
        if (!checkpointing) {
            page.setEnabled(false);
        }
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return task.call();
            }

            @Override
            protected void done() {
                T result;
                try {
                    result = get();
                } catch (ExecutionException exception) {
                    quitAfterCheckpoint = false;
                    showError.accept(I18n.text("file.failure", I18n.text(operation),
                            path == null ? I18n.text("file.notebook") : path.getFileName(),
                            exception.getCause().getMessage()));
                    return;
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    showError.accept(I18n.text("file.interrupted"));
                    return;
                } finally {
                    if (!checkpointing) {
                        page.setEnabled(!onHome);
                    }
                    checkpointing = false;
                    setEnabled(true);
                    scheduleRequestedOpen();
                }
                success.accept(result);
                if (quitAfterCheckpoint) {
                    quitAfterCheckpoint = false;
                    requestQuit();
                }
            }
        }.execute();
    }
}
