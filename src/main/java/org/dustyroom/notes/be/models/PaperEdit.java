package org.dustyroom.notes.be.models;

import java.awt.image.BufferedImage;
import java.io.IOException;

/** Owns the inactive side of a paper change. The sheet owns the active layers. */
final class PaperEdit {
    private Paper preset;
    private String name;
    private ImagePlacement placement = ImagePlacement.FIT;
    private SheetLayer background = new SheetLayer();
    private SheetLayer original = new SheetLayer();
    private long revision;

    PaperEdit(Paper preset, long revision) {
        this.preset = preset;
        this.revision = revision;
    }

    void image(BufferedImage rendered, BufferedImage source, String name) throws IOException {
        this.name = name;
        original.change(source);
        original.stage(true);
        original.setImage(null);
        background.change(rendered);
    }

    /** Complete all file I/O before transferring ownership or changing the active page. */
    BufferedImage prepare(NotebookSheet sheet) throws IOException {
        if (sheet.getPaper() == Paper.IMAGE) {
            sheet.getBackground().stagePaper();
            sheet.getOriginal().stage(true);
        }
        return background.read();
    }

    void exchange(NotebookSheet sheet, BufferedImage rendered) {
        SheetLayer previousBackground = sheet.getBackground();
        SheetLayer previousOriginal = sheet.getOriginal();
        String previousName = sheet.getPaperName();
        Paper previousPreset = sheet.getPaper();
        ImagePlacement previousPlacement = sheet.getPlacement();
        long previousRevision = sheet.getRevision();

        sheet.setBackground(background);
        sheet.getBackground().setImage(rendered);
        sheet.setOriginal(original);
        sheet.setPaper(preset);
        sheet.setPaperName(name);
        sheet.setPlacement(placement);
        sheet.setRevision(revision);

        background = previousBackground;
        original = previousOriginal;
        preset = previousPreset;
        name = previousName;
        placement = previousPlacement;
        revision = previousRevision;
        if (preset == Paper.IMAGE) {
            background.setImage(null);
            original.setImage(null);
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
