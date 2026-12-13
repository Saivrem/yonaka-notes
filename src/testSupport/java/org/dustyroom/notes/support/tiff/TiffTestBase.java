package org.dustyroom.notes.support.tiff;

import java.awt.Transparency;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.WritableRaster;
import java.io.IOException;
import java.nio.file.Path;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.ink.InkPixels;
import org.dustyroom.notes.support.notebook.NotebookTestBase;
import org.dustyroom.notes.support.notebook.RasterChecks;

public abstract class TiffTestBase extends NotebookTestBase {
    protected final PaperFiles paperFiles() {
        return resource(PaperFiles.class, () -> new PaperFiles(workspace, getProfile().papers()));
    }

    protected final StagingFiles stagingFiles() {
        return resource(StagingFiles.class, () -> new StagingFiles(workspace));
    }

    protected final Path install(String fixture) throws IOException {
        return resources.copy(fixture, workspace.resolve(Path.of(fixture).getFileName()));
    }

    protected final BufferedImage displaySource(String fixture, int border, String layout) throws IOException {
        BufferedImage source = openNotebook(install(fixture)).getPage();
        if (border != 0) {
            source = source.getSubimage(border, border,
                    source.getWidth() - 2 * border, source.getHeight() - 2 * border);
        }

        return switch (layout) {
            case "original" -> source;
            case "premultiplied" -> {
                source.coerceData(true);
                yield source;
            }
            case "reordered-rgb" -> {
                ComponentColorModel rgb = new ComponentColorModel(source.getColorModel().getColorSpace(),
                        false, false, Transparency.OPAQUE, DataBuffer.TYPE_BYTE);
                WritableRaster bands = source.getRaster().createWritableChild(0, 0, source.getWidth(),
                        source.getHeight(), 0, 0, new int[]{1, 2, 0});
                yield new BufferedImage(rgb, bands, false, null);
            }
            default -> throw new IllegalArgumentException(layout);
        };
    }

    protected final Notebook saveAndReopen(Notebook book, Path file, boolean saveAs) throws IOException {
        NotebookDocuments.save(book, file, saveAs);
        closeNotebook(book);
        return openNotebook(file);
    }

    protected final void assertPage(String fixture, Notebook book) throws IOException {
        RasterChecks.assertPixels(resources.image(fixture), book.getPage(), fixture);
    }

    protected final void assertInk(String fixture, Notebook book) throws IOException {
        resources.json(fixture, InkPixels.class).assertMatches(book.getPage(), fixture);
    }
}
