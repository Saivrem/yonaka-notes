package org.dustyroom.notes.be.models;

import java.awt.image.BufferedImage;
import java.io.IOException;
import org.dustyroom.notes.be.models.NotebookSheet.Layer;

/** Owns the inactive side of a paper change. The sheet owns the active layers. */
final class PaperEdit {
    private Paper preset;
    private String name;
    private ImagePlacement placement = ImagePlacement.FIT;
    private Layer background = new Layer();
    private Layer original = new Layer();
    private long revision;

    PaperEdit(Paper preset, long revision) {
        this.preset = preset;
        this.revision = revision;
    }

    void image(BufferedImage rendered, BufferedImage source, String name) throws IOException {
        this.name = name;
        original.change(source);
        original.stage(true);
        original.image = null;
        background.change(rendered);
    }

    /** Complete all file I/O before transferring ownership or changing the active page. */
    BufferedImage prepare(NotebookSheet sheet) throws IOException {
        if (sheet.paper == Paper.IMAGE) {
            sheet.background.stage(true);
            sheet.original.stage(true);
        }
        return background.read();
    }

    void exchange(NotebookSheet sheet, BufferedImage rendered) {
        Layer previousBackground = sheet.background;
        Layer previousOriginal = sheet.original;
        String previousName = sheet.paperName;
        Paper previousPreset = sheet.paper;
        ImagePlacement previousPlacement = sheet.placement;
        long previousRevision = sheet.revision;

        sheet.background = background;
        sheet.background.image = rendered;
        sheet.original = original;
        sheet.paper = preset;
        sheet.paperName = name;
        sheet.placement = placement;
        sheet.revision = revision;

        background = previousBackground;
        original = previousOriginal;
        preset = previousPreset;
        name = previousName;
        placement = previousPlacement;
        revision = previousRevision;
        if (preset == Paper.IMAGE) {
            background.image = null;
            original.image = null;
        } else {
            // Preset rasters may refer to a TIFF that the next Save will replace.
            release();
            background.reset();
            original.reset();
        }
    }

    void release() {
        background.release();
        original.release();
    }
}
