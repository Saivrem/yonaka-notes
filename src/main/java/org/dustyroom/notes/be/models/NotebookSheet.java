package org.dustyroom.notes.be.models;

import java.io.IOException;
import java.util.concurrent.Executor;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.RequiredArgsConstructor;

/** Session state follows the sheet when its position changes. */
@Getter(AccessLevel.PACKAGE)
@Setter(AccessLevel.PACKAGE)
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class NotebookSheet {
    private final SheetIdentity identity;

    NotebookSheet() {
        this(new SheetIdentity());
    }

    private final SheetLayer ink = new SheetLayer();
    private SheetLayer background = new SheetLayer();
    private SheetLayer original = new SheetLayer();
    private Paper paper;
    private String paperName;
    private ImagePlacement placement = ImagePlacement.FIT;
    private PrintResolution resolution;
    private int density = 1;
    private long revision;
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private long saved;

    boolean isModified() {
        return revision != saved;
    }

    void markSaved(long revision) {
        saved = revision;
    }

    void snapshotTo(NotebookSheet copy) {
        copy.paper = paper;
        copy.paperName = paperName;
        copy.revision = revision;
        copy.density = density;
        copy.resolution = resolution;
        copy.placement = placement;
        ink.snapshotTo(copy.ink, true);
        original.snapshotTo(copy.original, false);
        background.snapshotTo(copy.background, false);
    }

    void clearPaper(Executor cleanup) {
        paper = null;
        paperName = null;
        placement = ImagePlacement.FIT;
        background.change(null, cleanup);
        original.change(null, cleanup);
    }

    void stagePaper() throws IOException {
        background.stagePaper();
        original.stage(true);
    }

    void unload() throws IOException {
        ink.stage(false);
        background.stage(false);
        releaseImages();
    }

    void releaseImages() {
        ink.setImage(null);
        background.setImage(null);
        original.setImage(null);
    }

    void release() {
        ink.release();
        background.release();
        original.release();
    }
}
