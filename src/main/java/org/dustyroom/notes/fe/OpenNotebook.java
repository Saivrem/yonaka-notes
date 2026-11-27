package org.dustyroom.notes.fe;

import java.awt.Component;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.JFileChooser;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;

final class OpenNotebook extends SwingWorker<Notebook, Void> {
    private final Path path;
    private final Consumer<Notebook> showNotebook;
    private final Consumer<String> showError;
    private final Runnable finish;

    OpenNotebook(Path path, Consumer<Notebook> showNotebook, Consumer<String> showError, Runnable finish) {
        this.path = path;
        this.showNotebook = showNotebook;
        this.showError = showError;
        this.finish = finish;
    }

    static Path chooseFile(Component parent) {
        JFileChooser chooser = new JFileChooser();
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter("TIFF images (*.tif, *.tiff)", "tif", "tiff"));
        if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) {
            return chooser.getSelectedFile().toPath();
        }
        return null;
    }

    @Override
    protected Notebook doInBackground() throws IOException {
        return TiffReader.open(path);
    }

    @Override
    protected void done() {
        try {
            showNotebook.accept(get());
        } catch (ExecutionException exception) {
            showError.accept("Could not open %s as a TIFF image. Check that the file is readable and contains a valid TIFF page."
                    .formatted(path.getFileName()));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            showError.accept("Opening %s was interrupted.".formatted(path.getFileName()));
        } finally {
            finish.run();
        }
    }
}
