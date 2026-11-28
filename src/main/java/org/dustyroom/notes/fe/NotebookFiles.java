package org.dustyroom.notes.fe;

import java.awt.Component;
import org.dustyroom.notes.be.models.Notebook;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.io.TiffWriter;
import org.dustyroom.notes.be.services.NotebookFactory;

final class NotebookFiles extends JMenu {
    private final PageCanvas page;
    private final Supplier<Path> chooseSave;
    private final Consumer<String> showError;
    enum Decision { SAVE, DISCARD, CANCEL }

    private final Supplier<Decision> confirm;
    private final Runnable quit;
    private Path currentPath;

    NotebookFiles(PageCanvas page, Supplier<Path> chooseOpen, Supplier<Path> chooseSave, Consumer<String> showError,
                  Supplier<Decision> confirm, Runnable quit) {
        super("File");
        this.page = page;
        this.chooseSave = chooseSave;
        this.showError = showError;
        this.confirm = confirm;
        this.quit = quit;

        addItem("New Notebook", () -> leave(() -> {
            replace(NotebookFactory.createBlank());
            currentPath = null;
        }));
        addItem("Open…", () -> open(chooseOpen.get()));
        addItem("Save", () -> save(currentPath, null));
        addItem("Save As…", () -> save(null, null));
        addSeparator();
        addItem("Quit", this::requestQuit);
    }

    void requestQuit() {
        if (isEnabled()) {
            leave(() -> {
                release(page.notebook());
                quit.run();
            });
        }
    }

    private void leave(Runnable action) {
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

    private void addItem(String name, Runnable action) {
        JMenuItem item = new JMenuItem(name);
        item.addActionListener(event -> action.run());
        add(item);
    }

    static Path chooseFile(Component parent, boolean save) {
        JFileChooser chooser = new JFileChooser();
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter("TIFF images (*.tif, *.tiff)", "tif", "tiff"));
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
                    "Replace %s?".formatted(path.getFileName()), "Save As", JOptionPane.YES_NO_OPTION)
                    != JOptionPane.YES_OPTION) {
                return null;
            }
        }
        return path;
    }

    private void open(Path path) {
        if (path != null) {
            leave(() -> run("open", path, () -> TiffReader.open(path), notebook -> {
                replace(notebook);
                currentPath = path;
            }));
        }
    }

    private void replace(Notebook notebook) {
        Notebook previous = page.notebook();
        page.showNotebook(notebook);
        release(previous);
    }

    private static void release(Notebook notebook) {
        Thread.ofPlatform().name("notebook-cleanup").start(notebook::close);
    }

    void selectPage(int index) {
        Notebook notebook = page.notebook();
        if (isEnabled() && index >= 0 && index != notebook.currentIndex()) {
            run("load page from", currentPath, () -> {
                notebook.select(index);
                return notebook;
            }, page::showNotebook);
        }
    }

    void appendPage() {
        Notebook notebook = page.notebook();
        if (isEnabled()) {
            run("append page to", currentPath, () -> {
                notebook.append();
                return notebook;
            }, page::showNotebook);
        }
    }

    private void save(Path current, Runnable afterSave) {
        Path target = current == null ? chooseSave.get() : current;
        if (target == null) {
            return;
        }

        Notebook notebook = page.notebook();
        run("save", target, () -> {
            TiffWriter.save(notebook, target);
            notebook.savedTo(target);
            return target;
        }, path -> {
            currentPath = path;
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
                    showError.accept("Could not %s %s. %s".formatted(operation, path == null ? "notebook" : path.getFileName(),
                            exception.getCause().getMessage()));
                    return;
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    showError.accept("File operation interrupted.");
                    return;
                } finally {
                    page.setEnabled(true);
                    setEnabled(true);
                }
                success.accept(result);
            }
        }.execute();
    }
}
