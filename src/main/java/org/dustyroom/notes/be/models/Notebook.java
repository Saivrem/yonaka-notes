package org.dustyroom.notes.be.models;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.TiffLayers;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.services.InkPen;
import org.dustyroom.notes.be.services.PaperRenderer;
import org.dustyroom.notes.be.utils.RasterImages;

public final class Notebook implements AutoCloseable {
    public static final int NEW_PAGE_DENSITY = 2;
    static final long HISTORY_BUDGET = 64L * 1024 * 1024;
    private final ExecutorService historyWorker = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon(true).name("notebook-undo").factory());
    private static final int HISTORY_DEPTH = 5;
    private final List<NotebookSheet> sheets = new ArrayList<>();
    private List<NotebookSheet> savedOrder;
    private final Set<NotebookSheet> cached = new HashSet<>();
    private final Deque<Step> undo = new ArrayDeque<>();
    private final Deque<Step> redo = new ArrayDeque<>();
    private NotebookInfo info = new NotebookInfo(UUID.randomUUID(), "", "");
    private Paper defaultPaper = Paper.PLAIN;
    private Path source;
    private int current;
    private volatile BufferedImage page;
    private boolean modified;
    private long sequence;
    private InkEdit gesture;

    private record Step(NotebookSheet sheet, InkEdit ink, PaperEdit paper, int removedIndex) {
        boolean deletion() {
            return removedIndex >= 0;
        }
    }

    public Notebook(BufferedImage page) {
        this(null, 1, page);
    }

    public static Notebook blank(int width, int height) {
        Notebook notebook = new Notebook(RasterImages.blank(Math.multiplyExact(width, NEW_PAGE_DENSITY),
                Math.multiplyExact(height, NEW_PAGE_DENSITY)));
        notebook.active().density = NEW_PAGE_DENSITY;
        return notebook;
    }

    public int density(int index) {
        return sheets.get(index).density;
    }

    public Notebook(Path source, int count, BufferedImage first) {
        this.source = source;
        for (int index = 0; index < count; index++) {
            sheets.add(new NotebookSheet());
        }
        savedOrder = List.copyOf(sheets);
        page = Objects.requireNonNull(first);
        active().ink.image = first;
        cached.add(active());
    }

    public PrintResolution resolution(int index) {
        return sheets.get(index).resolution;
    }

    public NotebookInfo info() {
        return info;
    }

    public void loadInfo(NotebookInfo metadata) {
        info = metadata.withId(Objects.requireNonNullElse(metadata.id(), id()));
    }

    public UUID id() {
        return info.id();
    }

    public void setId(UUID id) {
        info = info.withId(Objects.requireNonNull(id));
    }

    public void loadPapers(NotebookPaper presets) {
        defaultPaper = presets.defaultPaper();
        for (int index = 0; index < sheets.size(); index++) {
            sheets.get(index).paper = presets.overrides().get(index);
        }
    }

    private NotebookSheet active() {
        return sheets.get(current);
    }

    public Paper paper(int index) {
        return Objects.requireNonNullElse(sheets.get(index).paper, defaultPaper);
    }

    public void attachLayers(List<TiffLayers.Page> pages) {
        for (int index = 0; index < pages.size(); index++) {
            NotebookSheet sheet = sheets.get(index);
            TiffLayers.Page layer = pages.get(index);
            sheet.paperName = layer.paperName();
            sheet.resolution = layer.resolution();
            sheet.density = layer.density() == NEW_PAGE_DENSITY ? NEW_PAGE_DENSITY : 1;
            sheet.ink.stored = new StoredPage(source, index, layer.ink());
            sheet.background.stored = directory(index, layer.background());
            sheet.original.stored = directory(index, layer.original());
            sheet.placement = Objects.requireNonNullElse(layer.placement(), ImagePlacement.FIT);
        }
    }

    private StoredPage directory(int index, long offset) {
        return offset == 0 ? null : new StoredPage(source, index, offset);
    }

    public Paper defaultPaper() {
        return defaultPaper;
    }

    public StoredPage storedBackground(int index) {
        return sheets.get(index).background.stored;
    }

    public BufferedImage cachedBackground(int index) {
        return sheets.get(index).background.image;
    }

    public BufferedImage readBackground(int index) throws IOException {
        return sheets.get(index).background.read();
    }

    public String paperName(int index) {
        return sheets.get(index).paperName;
    }

    public ImagePlacement placement(int index) {
        return sheets.get(index).placement;
    }

    public BufferedImage readOriginal(int index) throws IOException {
        StoredPage stored = sheets.get(index).original.stored;
        if (stored != null) {
            return stored.read(0);
        }
        // Notebooks saved before adjustable paper carry the original fitted sheet.
        return readBackground(index);
    }

    public void fitImagePaper(BufferedImage original) throws IOException {
        fitImagePaper(original, null);
    }

    public void fitImagePaper(BufferedImage original, String name) throws IOException {
        installImage(original, false, name);
    }

    private void installImage(BufferedImage original, boolean append, String name) throws IOException {
        // TIFF palettes have no per-entry alpha. Expand transparent palettes before storing the source.
        if (original.getColorModel() instanceof java.awt.image.IndexColorModel palette && palette.hasAlpha()) {
            original = palette.convertToIntDiscrete(original.getRaster(), false);
        }
        int width = append ? original.getWidth() : page.getWidth();
        int height = append ? original.getHeight() : page.getHeight();
        BufferedImage paper = PaperRenderer.fitImage(original, width, height);
        NotebookSheet sheet = append ? new NotebookSheet() : active();
        if (append) {
            appendImageSheet(sheet, original, paper, NEW_PAGE_DENSITY, null, ImagePlacement.FIT);
        } else {
            changeImagePaper(paper, original, name);
        }
    }

    private void appendImageSheet(NotebookSheet sheet, BufferedImage original, BufferedImage paper,
                              int density, PrintResolution resolution, ImagePlacement placement) throws IOException {
        NotebookSheet.Layer prepared = new NotebookSheet.Layer();
        prepared.change(original);
        try {
            prepared.stage(true);
            prepared.image = null;
            appendBlank(sheet, paper.getWidth(), paper.getHeight(), density, resolution);
        } catch (IOException | RuntimeException failure) {
            prepared.release();
            throw failure;
        }
        sheet.original.release();
        sheet.original = prepared;
        sheet.paper = Paper.IMAGE;
        sheet.placement = placement;
        sheet.background.change(paper);
        modified = true;
    }

    public void adjustImage(BufferedImage original, ImagePlacement placement) throws IOException {
        if (paper(current) != Paper.IMAGE) {
            throw new IllegalStateException("Page has no image background");
        }
        if (placement(current).equals(placement)) {
            return;
        }
        BufferedImage rendered = PaperRenderer.renderImage(original, page.getWidth(), page.getHeight(), placement);
        NotebookSheet sheet = active();
        if (sheet.original.stored == null) {
            sheet.original.change(original);
            sheet.original.stage(true);
            sheet.original.image = null;
        }
        sheet.placement = placement;
        sheet.background.change(rendered);
        modified = true;
    }

    public void setImagePaper(BufferedImage image) throws IOException {
        if (image.getWidth() != page.getWidth() || image.getHeight() != page.getHeight()) {
            throw new IllegalArgumentException("Background must match the sheet dimensions");
        }
        changeImagePaper(image, null, null);
    }

    private void changeImagePaper(BufferedImage rendered, BufferedImage original, String name) throws IOException {
        finishGesture();
        PaperEdit edit = new PaperEdit(Paper.IMAGE, ++sequence);
        try {
            edit.image(rendered, original, name);
        } catch (IOException | RuntimeException failure) {
            edit.release();
            throw failure;
        }
        changePaper(active(), edit);
    }

    public void applyPaper(Paper preset) {
        if (preset == Paper.IMAGE) {
            throw new IllegalArgumentException("An image is specific to its sheet");
        }
        if (defaultPaper != preset || sheets.stream().anyMatch(sheet -> sheet.paper != null && sheet.paper != preset)) {
            defaultPaper = preset;
            sheets.forEach(NotebookSheet::clearPaper);
            modified = true;
        }
    }

    public void setPaper(int index, Paper preset) throws IOException {
        if (preset == Paper.IMAGE) {
            throw new IllegalArgumentException("Use setImagePaper to supply the background");
        }
        if (paper(index) != preset) {
            NotebookSheet sheet = sheets.get(index);
            finishGesture();
            changePaper(sheet, new PaperEdit(preset, ++sequence));
        }
    }

    private void changePaper(NotebookSheet sheet, PaperEdit edit) throws IOException {
        try {
            BufferedImage rendered = edit.prepare(sheet);
            edit.exchange(sheet, rendered);
        } catch (IOException | RuntimeException failure) {
            edit.release();
            throw failure;
        }
        remember(new Step(sheet, null, edit, -1));
    }

    public BufferedImage cachedPage(int index) {
        return sheets.get(index).ink.image;
    }

    public BufferedImage page() {
        return page;
    }

    public int pageCount() {
        return sheets.size();
    }

    public int currentIndex() {
        return current;
    }

    public boolean isModified() {
        return modified || gesture != null || !sheets.equals(savedOrder) || sheets.stream()
                .anyMatch(sheet -> sheet.revision != sheet.saved);
    }

    public void draw(Point start, Point end, int width) {
        draw(start, end, width, width);
    }

    public void draw(Point start, Point end, double startWidth, double endWidth) {
        stroke(new InkPen(false), start, end, startWidth, endWidth);
    }

    public void erase(Point start, Point end, int width) {
        erase(start, end, width, width);
    }

    public void erase(Point start, Point end, double startWidth, double endWidth) {
        stroke(new InkPen(true), start, end, startWidth, endWidth);
    }

    public void stroke(InkPen pen, Point start, Point end, double startWidth, double endWidth) {
        if (pen.color().getAlpha() == 0) {
            return;
        }
        if (RasterImages.isGray(page) && (pen.color().getRGB() & 0xffffff) != 0) {
            page = RasterImages.colorizeGray(page);
            active().ink.change(page);
        } else if (page.getColorModel() instanceof java.awt.image.IndexColorModel
                || (pen.isErasing() && page.getTransparency() != java.awt.Transparency.TRANSLUCENT)) {
            page = RasterImages.withAlpha(page);
            active().ink.change(page);
        }
        boolean standalone = gesture == null;
        if (standalone) {
            beginGesture();
        }
        try {
            pen.stroke(page, start, end, startWidth, endWidth, (x, y) -> gesture.capture(page, x, y));
        } finally {
            if (standalone) {
                finishGesture();
            }
        }
    }

    public void moveInk(Rectangle selection, int dx, int dy) {
        Rectangle source = selection.intersection(page.getRaster().getBounds());
        if (source.isEmpty() || (dx == 0 && dy == 0)) {
            return;
        }
        finishGesture();
        BufferedImage target = editableInk();
        InkEdit move = new InkEdit(active().revision, ++sequence);
        move.prepareMove(target, source, dx, dy);
        applyPreparedEdit(target, move);
    }

    public void clearInk() {
        finishGesture();
        BufferedImage target = editableInk();
        InkEdit clear = new InkEdit(active().revision, ++sequence);
        clear.prepareClear(target);
        applyPreparedEdit(target, clear);
    }

    private BufferedImage editableInk() {
        if (page.getTransparency() != java.awt.Transparency.TRANSLUCENT
                || page.getColorModel() instanceof java.awt.image.IndexColorModel) {
            return RasterImages.withAlpha(page);
        }
        return page;
    }

    private void applyPreparedEdit(BufferedImage target, InkEdit edit) {
        if (!edit.tiles.isEmpty()) {
            edit.applyResident(target, true);
            page = target;
            active().ink.change(target);
            commitEdit(edit);
        }
    }

    public void beginGesture() {
        finishGesture();
        gesture = new InkEdit(active().revision, ++sequence);
    }

    public void finishGesture() {
        if (gesture == null) {
            return;
        }
        if (gesture.finish(page)) {
            commitEdit(gesture);
        }
        gesture = null;
    }

    private void commitEdit(InkEdit edit) {
        NotebookSheet sheet = active();
        sheet.ink.change(page);
        sheet.revision = edit.after;
        remember(new Step(sheet, edit, null, -1));
    }

    private void remember(Step step) {
        for (Step abandoned : redo) {
            discardEdit(abandoned);
        }
        redo.clear();
        undo.addLast(step);
        if (undo.size() > HISTORY_DEPTH) {
            Step expired = undo.removeFirst();
            if (expired.deletion()) {
                historyWorker.execute(expired.sheet()::release);
            } else {
                discardEdit(expired);
            }
        }

        // New edits clear Redo. Undo/Redo only transfer the same steps and never
        // promote staged rasters, so the combined budget is unchanged by replay.
        long resident = 64 * 1024; // Small history records, queues and archive descriptors.
        for (Step candidate : undo) {
            if (candidate.ink() != null) {
                resident += candidate.ink().plannedResidentBytes();
            }
        }
        for (Step candidate : undo) {
            if (resident <= HISTORY_BUDGET) {
                break;
            }
            if (candidate.ink() != null) {
                long bytes = candidate.ink().plannedResidentBytes();
                if (bytes > 0) {
                    candidate.ink().spill(historyWorker);
                    resident -= bytes;
                }
            }
        }
    }

    private void discardEdit(Step step) {
        if (step.ink() != null) {
            step.ink().discard(historyWorker);
        } else if (step.paper() != null) {
            historyWorker.execute(step.paper()::release);
        }
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }

    /** Applies an ink step without I/O. Other steps require navigation on the file worker. */
    public boolean replayActiveInk(boolean forward) {
        Deque<Step> from = forward ? redo : undo;
        Step step = from.peekLast();
        if (step == null) {
            return true;
        }
        if (step.ink() == null || step.sheet() != active()) {
            return false;
        }
        if (!step.ink().applyResident(page, forward)) {
            return false;
        }
        finishInkReplay(step, forward);
        from.removeLast();
        (forward ? undo : redo).addLast(step);
        return true;
    }

    private void finishInkReplay(Step step, boolean forward) {
        active().ink.change(page);
        active().revision = forward ? step.ink().after : step.ink().before;
    }

    public void undo() throws IOException {
        replay(false);
    }

    public void redo() throws IOException {
        replay(true);
    }

    private void replay(boolean forward) throws IOException {
        finishGesture();
        Deque<Step> from = forward ? redo : undo;
        Step step = from.peekLast();
        if (step == null) {
            return;
        }
        NotebookSheet sheet = step.sheet();
        if (step.paper() != null) {
            BufferedImage rendered = step.paper().prepare(sheet);
            if (sheet != active()) {
                int index = sheets.indexOf(sheet);
                activate(index, readPage(index));
            }
            step.paper().exchange(sheet, rendered);
            warmNeighbors();
        } else if (step.ink() != null) {
            if (sheet == active()) {
                step.ink().prepareReplay(page, forward).accept(page);
            } else {
                int index = sheets.indexOf(sheet);
                BufferedImage target = readPage(index);
                BufferedImage background = readBackground(index);
                Consumer<BufferedImage> apply = step.ink().prepareReplay(target, forward);
                activate(index, target);
                sheet.background.image = background;
                apply.accept(target);
                warmNeighbors();
            }
            finishInkReplay(step, forward);
        } else if (forward) {
            removeSheet(sheets.indexOf(sheet));
        } else {
            restoreSheet(step);
        }
        from.removeLast();
        (forward ? undo : redo).addLast(step);
    }

    private void restoreSheet(Step step) throws IOException {
        NotebookSheet sheet = step.sheet();
        int index = step.removedIndex();
        BufferedImage ink = sheet.ink.read();
        BufferedImage background = sheet.background.read();
        sheets.add(index, sheet);
        try {
            activate(index, ink);
        } catch (IOException failure) {
            sheets.remove(index);
            throw failure;
        }
        sheet.background.image = background;
        warmNeighbors();
    }

    public void deletePage(int index) throws IOException {
        NotebookSheet sheet = sheets.get(index);
        removeSheet(index);
        remember(new Step(sheet, null, null, index));
    }

    private void removeSheet(int index) throws IOException {
        if (sheets.size() == 1) {
            throw new IllegalStateException("The notebook must contain at least one page.");
        }
        finishGesture();
        NotebookSheet sheet = sheets.get(index);
        Paper preset = paper(index);
        sheet.ink.stage(true);
        sheet.background.stage(true);
        sheet.original.stage(true);
        int neighbor = index + 1 < sheets.size() ? index + 1 : index - 1;
        select(neighbor);
        sheets.remove(index);
        current = Math.min(index, sheets.size() - 1);
        sheet.paper = preset;
        cached.remove(sheet);
        sheet.ink.image = null;
        sheet.background.image = null;
    }

    public BufferedImage readPage(int index) throws IOException {
        return sheets.get(index).ink.read();
    }

    public record StoredPage(Path file, int index, long offset) {
        public BufferedImage read(int previewSize) throws IOException {
            return preview(previewSize).image();
        }

        public TiffReader.Preview preview(int size) throws IOException {
            return TiffReader.readDirectory(file, offset, size);
        }
    }

    public StoredPage storedPage(int index) {
        return sheets.get(index).ink.stored;
    }

    public void select(int index) throws IOException {
        BufferedImage next = readPage(index);
        BufferedImage background = readBackground(index);
        activate(index, next);
        if (background != null) {
            active().background.image = background;
        }
        warmNeighbors();
    }

    public void appendWithSamePaper() throws IOException {
        Paper preset = paper(current);
        if (preset != Paper.IMAGE) {
            append();
            if (preset != defaultPaper) {
                active().paper = preset;
            }
            return;
        }

        int factor = appendFactor();
        int width = page.getWidth() * factor;
        int height = page.getHeight() * factor;
        ImagePlacement placement = placement(current);
        if (factor != 1) {
            try {
                placement = new ImagePlacement(Math.multiplyExact(placement.x(), factor),
                        Math.multiplyExact(placement.y(), factor), placement.scale(), placement.opacity());
            } catch (ArithmeticException failure) {
                throw new IOException(I18n.text("error.backgroundOffset"), failure);
            }
        }
        BufferedImage original = readOriginal(current);
        BufferedImage paper;
        if (factor == 1) {
            BufferedImage rendered = readBackground(current);
            paper = new BufferedImage(rendered.getColorModel(), rendered.copyData(null),
                    rendered.isAlphaPremultiplied(), null);
        } else {
            paper = PaperRenderer.renderImage(original, width, height, placement);
        }

        NotebookSheet copy = new NotebookSheet();
        copy.paperName = paperName(current);
        appendImageSheet(copy, original, paper, density(current) * factor, resolution(current), placement);
    }

    public void append() throws IOException {
        int factor = appendFactor();
        appendBlank(new NotebookSheet(), page.getWidth() * factor, page.getHeight() * factor, density(current) * factor, resolution(current));
    }

    private int appendFactor() throws IOException {
        int factor = resolution(current) == null ? NEW_PAGE_DENSITY / density(current) : 1;
        if ((long) page.getWidth() * page.getHeight() > Integer.MAX_VALUE / (factor * factor)) {
            throw new IOException(I18n.text("error.resolutionLimit"));
        }
        return factor;
    }

    public void appendImage(BufferedImage paper) throws IOException {
        installImage(paper, true, null);
    }

    public void append(SheetSize size) throws IOException {
        appendBlank(new NotebookSheet(), size.width(), size.height(), NEW_PAGE_DENSITY, PrintResolution.dpi(size.dpi()));
    }

    private void appendBlank(NotebookSheet sheet, int width, int height, int density, PrintResolution resolution) throws IOException {
        BufferedImage blank = RasterImages.blank(width, height);
        sheet.density = density;
        sheet.resolution = resolution;
        sheets.add(sheet);
        int index = sheets.size() - 1;
        try {
            activate(index, blank);
        } catch (IOException failure) {
            sheets.removeLast();
            throw failure;
        }
    }

    private void activate(int index, BufferedImage next) throws IOException {
        finishGesture();
        List<NotebookSheet> neighbors = sheets.subList(Math.max(0, index - 1), Math.min(sheets.size(), index + 2));
        Set<NotebookSheet> evicted = new HashSet<>(cached);
        evicted.removeAll(neighbors);
        for (NotebookSheet sheet : evicted) {
            sheet.ink.stage(false);
            sheet.background.stage(false);
        }
        for (NotebookSheet sheet : evicted) {
            sheet.ink.image = null;
            sheet.background.image = null;
        }
        cached.removeAll(evicted);
        current = index;
        page = next;
        active().ink.image = next;
        cached.add(active());
    }

    public void warmNeighbors() {
        for (int neighbor : new int[]{current - 1, current + 1}) {
            if (neighbor >= 0 && neighbor < sheets.size() && cachedPage(neighbor) == null) {
                try {
                    BufferedImage image = readPage(neighbor);
                    BufferedImage background = readBackground(neighbor);
                    NotebookSheet sheet = sheets.get(neighbor);
                    sheet.ink.image = image;
                    sheet.background.image = background;
                    cached.add(sheet);
                } catch (IOException ignored) {
                    // An unreadable neighbor is reported if the user selects it.
                }
            }
        }
    }

    public void savedTo(Path target) throws IOException {
        savedTo(target, TiffLayers.read(target));
    }

    public void savedTo(Path target, List<TiffLayers.Page> pages) {
        finishGesture();
        source = target;
        attachLayers(pages);
        savedOrder = List.copyOf(sheets);
        for (NotebookSheet sheet : sheets) {
            sheet.saved = sheet.revision;
            sheet.release();
        }
        modified = false;
    }

    @Override
    public void close() {
        for (Deque<Step> stack : List.of(undo, redo)) {
            for (Step step : stack) {
                discardEdit(step);
            }
        }
        historyWorker.close();
        sheets.forEach(NotebookSheet::release);
        undo.stream()
            .filter(Step::deletion)
            .map(Step::sheet)
            .forEach(NotebookSheet::release);
        undo.clear();
        redo.clear();
    }
}
