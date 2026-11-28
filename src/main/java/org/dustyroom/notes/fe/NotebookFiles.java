package org.dustyroom.notes.fe;

import java.awt.Component;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.dustyroom.notes.be.models.ImagePlacement;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.SheetSize;
import org.dustyroom.notes.be.persistence.PaperStore;
import org.dustyroom.notes.be.services.NotebookDocuments;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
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
    enum Decision { SAVE, DISCARD, CANCEL }

    private final Supplier<Decision> confirm;
    private final Runnable quit;
    private final ExecutorService cleanup = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("notebook-cleanup").factory());
    private boolean handlingCommand;
    private final PaperStore papers = PaperStore.local();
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
        addItem("Save As…", () -> save(null, null, true));
        addSeparator();
        addItem("Quit", this::confirmQuit);
    }

    void requestQuit() {
        handleCommand(this::confirmQuit);
    }

    private void confirmQuit() {
        leave(() -> {
            setEnabled(false);
            page.setEnabled(false);
            release(page.notebook());
            cleanup.execute(() -> SwingUtilities.invokeLater(quit));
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
        item.addActionListener(event -> handleCommand(action));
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

    static Path chooseImage(Component parent) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Images", ImageIO.getReaderFileSuffixes()));
        return chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile().toPath() : null;
    }

    void importPaper(Path path) {
        if (path == null || !isEnabled()) {
            return;
        }
        Notebook notebook = page.notebook();
        run("load image from", path, () -> {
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
        run("load background from", currentPath, () -> notebook.readOriginal(index), original -> {
            ImagePlacement initial = notebook.placement(index);
            ImagePlacement selected = ImageAdjustment.choose(page, original, notebook.page(), initial);
            if (selected != null && !selected.equals(initial)) {
                run("adjust background in", currentPath, () -> {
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
        run("create page from", path, () -> {
            notebook.appendImage(readImage(path));
            return notebook;
        }, page::showNotebook);
    }

    private static BufferedImage readImage(Path path) throws IOException {
        BufferedImage image = ImageIO.read(path.toFile());
        if (image == null) {
            throw new IOException("Unsupported image format");
        }
        return image;
    }

    private void open(Path path) {
        if (path != null) {
            leave(() -> run("open", path, () -> TiffReader.open(path, papers), notebook -> {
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

    private void release(Notebook notebook) {
        cleanup.execute(notebook::close);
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
        appendPage(false);
    }

    void appendSizedPage(SheetSize size) {
        if (size != null && isEnabled()) {
            Notebook notebook = page.notebook();
            run("append page to", currentPath, () -> {
                notebook.append(size);
                return notebook;
            }, page::showNotebook);
        }
    }

    void appendPage(boolean samePaper) {
        Notebook notebook = page.notebook();
        if (isEnabled()) {
            run("append page to", currentPath, () -> {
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
        run("save", target, () -> {
            NotebookDocuments.save(notebook, target, copy);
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
