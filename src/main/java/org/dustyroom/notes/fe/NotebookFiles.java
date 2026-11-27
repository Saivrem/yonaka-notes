package org.dustyroom.notes.fe;

import java.awt.Component;
import java.awt.image.BufferedImage;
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
    private Path currentPath;

    NotebookFiles(PageCanvas page, Supplier<Path> chooseOpen, Supplier<Path> chooseSave, Consumer<String> showError) {
        super("File");
        this.page = page;
        this.chooseSave = chooseSave;
        this.showError = showError;

        addItem("New Notebook", () -> {
            page.showNotebook(NotebookFactory.createBlank());
            currentPath = null;
        });
        addItem("Open…", () -> open(chooseOpen.get()));
        addItem("Save", () -> save(currentPath));
        addItem("Save As…", () -> save(null));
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
            run("open", path, () -> TiffReader.open(path), notebook -> {
                page.showNotebook(notebook);
                currentPath = path;
            });
        }
    }

    private void save(Path current) {
        Path target = current == null ? chooseSave.get() : current;
        if (target == null) {
            return;
        }

        BufferedImage image = page.page();
        BufferedImage snapshot = new BufferedImage(image.getColorModel(), image.copyData(null),
                image.isAlphaPremultiplied(), null);
        run("save", target, () -> {
            TiffWriter.save(snapshot, target);
            return target;
        }, path -> currentPath = path);
    }

    private <T> void run(String operation, Path path, Callable<T> task, Consumer<T> success) {
        setEnabled(false);
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return task.call();
            }

            @Override
            protected void done() {
                try {
                    success.accept(get());
                } catch (ExecutionException exception) {
                    showError.accept("Could not %s %s. %s".formatted(operation, path.getFileName(),
                            exception.getCause().getMessage()));
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    showError.accept("File operation interrupted.");
                } finally {
                    setEnabled(true);
                }
            }
        }.execute();
    }
}
