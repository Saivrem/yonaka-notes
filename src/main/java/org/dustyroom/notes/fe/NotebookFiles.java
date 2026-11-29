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
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.SheetSize;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.be.services.NotebookDocuments;
import java.nio.file.Files;
import java.nio.file.Path;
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
import org.dustyroom.notes.be.services.NotebookFactory;

final class NotebookFiles extends JMenu {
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
    private final PaperStore papers = PaperStore.local();
    private Path currentPath;
    private HomePanel home;
    private boolean onHome;

    void attachHome(HomePanel panel) {
        home = panel;
    }

    void setOnHome(boolean value) {
        onHome = value;
        page.setEnabled(!value);
        getItem(2).setEnabled(!value);
        getItem(3).setEnabled(!value);
    }


    NotebookFiles(PageCanvas page, Supplier<Path> chooseOpen, Supplier<Path> chooseSave, Consumer<String> showError,
                  Supplier<Decision> confirm, Runnable quit) {
        this(page, chooseOpen, chooseSave, showError, confirm, quit, () -> CoverPicker.prompt(page));
    }

    NotebookFiles(PageCanvas page, Supplier<Path> chooseOpen, Supplier<Path> chooseSave, Consumer<String> showError,
                  Supplier<Decision> confirm, Runnable quit, Supplier<NotebookInfo> newDetails) {
        UiText.text(this, "menu.file");
        this.page = page;
        this.chooseSave = chooseSave;
        this.showError = showError;
        this.confirm = confirm;
        this.quit = quit;
        page.addPropertyChangeListener("historyNavigation", event -> {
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
        addItem("file.new", () -> leave(() -> {
            NotebookInfo info = newDetails.get();
            if (info != null) {
                create(info, chooseSave.get());
            }
        })).setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_N, shortcut));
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
        handleCommand(this::confirmQuit);
    }

    private void confirmQuit() {
        leave(() -> {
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
        });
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
        }
    }

    private void leave(Runnable action) {
        if (onHome) {
            home.leave(action);
            return;
        }
        page.finishStroke();
        if (!page.notebook().isModified()) {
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
        handleCommand(() -> leave(() -> {
            replace(NotebookFactory.createBlank());
            currentPath = null;
            showHome.run();
        }));
    }

    private JMenuItem addItem(String name, Runnable action) {
        JMenuItem item = UiText.item(name);
        item.addActionListener(event -> handleCommand(action));
        return add(item);
    }

    static Path chooseFile(Component parent, boolean save) {
        JFileChooser chooser = new JFileChooser();
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter(I18n.text("file.tiff"), "tif", "tiff"));
        int result = save ? chooser.showSaveDialog(parent) : chooser.showOpenDialog(parent);
        if (result != JFileChooser.APPROVE_OPTION) {
            return null;
        }

        Path path = chooser.getSelectedFile().toPath();
        if (save) {
            String name = path.getFileName().toString();
            String lower = name.toLowerCase(Locale.ROOT);
            if (!lower.endsWith(".tif") && !lower.endsWith(".tiff")) {
                path = path.resolveSibling(name + ".tif");
            }
            if (Files.exists(path) && JOptionPane.showConfirmDialog(parent,
                    I18n.text("file.replace", path.getFileName()), I18n.text("file.saveAs"), JOptionPane.YES_NO_OPTION)
                    != JOptionPane.YES_OPTION) {
                return null;
            }
        }
        return path;
    }

    static Path chooseImage(Component parent) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter(I18n.text("file.images"), ImageIO.getReaderFileSuffixes()));
        return chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile().toPath() : null;
    }

    void importPaper(Path path) {
        if (path == null || !isEnabled()) {
            return;
        }
        Notebook notebook = page.notebook();
        run("op.image", path, () -> {
            notebook.fitImagePaper(readImage(path));
            return notebook;
        }, page::showNotebook);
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
            notebook.appendImage(readImage(path));
            return notebook;
        }, page::showNotebook);
    }

    private static BufferedImage readImage(Path path) throws IOException {
        BufferedImage image = ImageIO.read(path.toFile());
        if (image == null) {
            throw new IOException(I18n.text("file.unsupported"));
        }
        return image;
    }

    private void create(NotebookInfo info, Path path) {
        if (path == null) {
            return;
        }
        run("op.create", path, () -> {
            Notebook book = NotebookFactory.createBlank();
            try {
                book.loadInfo(info);
                NotebookDocuments.save(book, path, false);
                return book;
            } catch (IOException | RuntimeException failure) {
                book.close();
                throw failure;
            }
        }, book -> opened(path, book));
    }

    private void opened(Path path, Notebook notebook) {
        replace(notebook);
        currentPath = path;
        firePropertyChange("documentOpened", null, new Document(path, notebook.id()));
    }

    void open(Path path) {
        if (path != null && isEnabled()) {
            leave(() -> run("op.open", path, () -> TiffReader.open(path, papers), notebook -> opened(path, notebook)));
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
        notebook.setPaper(index, preset);
        page.showNotebook(notebook);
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
        Path target = current == null ? chooseSave.get() : current;
        if (target == null) {
            return;
        }

        Notebook notebook = page.notebook();
        run("op.save", target, () -> {
            NotebookDocuments.save(notebook, target, copy);
            return target;
        }, path -> {
            boolean newPath = !path.equals(currentPath);
            currentPath = path;
            firePropertyChange(newPath ? "documentOpened" : "documentSaved", null, new Document(path, notebook.id()));
            if (afterSave != null) {
                afterSave.run();
            }
        });
    }

    private <T> void run(String operation, Path path, Callable<T> task, Consumer<T> success) {
        setEnabled(false);
        page.setEnabled(false);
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
                    showError.accept(I18n.text("file.failure", I18n.text(operation),
                            path == null ? I18n.text("file.notebook") : path.getFileName(),
                            exception.getCause().getMessage()));
                    return;
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    showError.accept(I18n.text("file.interrupted"));
                    return;
                } finally {
                    page.setEnabled(!onHome);
                    setEnabled(true);
                }
                success.accept(result);
            }
        }.execute();
    }
}
