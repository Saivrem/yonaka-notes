package org.dustyroom.notes.be.models;

import org.dustyroom.notes.be.io.TiffPage;
import org.dustyroom.notes.be.io.JpegPaper;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import lombok.Getter;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.io.TiffLayers;
import org.dustyroom.notes.be.io.TiffGeneration;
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
    private List<Object> savedOrder;
    private final Set<NotebookSheet> cached = new HashSet<>();
    private final Deque<NotebookEdit> undo = new ArrayDeque<>();
    private final Deque<NotebookEdit> redo = new ArrayDeque<>();
    @Getter
    private NotebookInfo info = new NotebookInfo(UUID.randomUUID(), "", "");
    @Getter
    private Paper defaultPaper = Paper.PLAIN;
    private TiffGeneration source;
    private int current;
    @Getter
    private volatile BufferedImage page;
    private volatile BufferedImage visiblePaper;
    private long documentRevision;
    private long savedDocumentRevision;
    private long sequence;
    private InkEdit gesture;

    private Notebook() {
    }

    /** Captures the layer sources used by the TIFF writer. Close after encoding. */
    public Notebook snapshot() {
        Notebook snapshot = new Notebook();
        try {
            snapshot.info = info;
            snapshot.defaultPaper = defaultPaper;
            snapshot.current = current;
            snapshot.documentRevision = documentRevision;
            snapshot.savedDocumentRevision = documentRevision;
            if (source != null) {
                snapshot.source = source.retain();
            }
            for (NotebookSheet sheet : sheets) {
                NotebookSheet copy = new NotebookSheet(sheet.getIdentity());
                snapshot.sheets.add(copy);
                copy.setPaper(sheet.getPaper());
                copy.setPaperName(sheet.getPaperName());
                copy.setRevision(sheet.getRevision());
                copy.setDensity(sheet.getDensity());
                copy.setResolution(sheet.getResolution());
                copy.setPlacement(sheet.getPlacement());
                sheet.getInk().snapshotTo(copy.getInk(), true);
                sheet.getOriginal().snapshotTo(copy.getOriginal(), false);
                sheet.getBackground().snapshotTo(copy.getBackground(), false);
            }
            NotebookSheet activeCopy = snapshot.active();
            snapshot.page = activeCopy.getInk().getImage();
            if (snapshot.page == null) {
                snapshot.page = RasterImages.copy(page);
                activeCopy.getInk().setImage(snapshot.page);
            }
            snapshot.cached.add(activeCopy);
            snapshot.savedOrder = snapshot.sheetOrder();
            return snapshot;
        } catch (RuntimeException | Error failure) {
            snapshot.close();
            throw failure;
        }
    }

    public Notebook(BufferedImage page) {
        this(null, 1, page);
    }

    public static Notebook blank(int width, int height) {
        Notebook notebook = new Notebook(RasterImages.blank(Math.multiplyExact(width, NEW_PAGE_DENSITY),
                Math.multiplyExact(height, NEW_PAGE_DENSITY)));
        notebook.active().setDensity(NEW_PAGE_DENSITY);
        return notebook;
    }

    public int density(int index) {
        return sheets.get(index).getDensity();
    }

    public Notebook(Path source, int count, BufferedImage first) {
        this.source = source == null ? null : new TiffGeneration(source);
        for (int index = 0; index < count; index++) {
            sheets.add(new NotebookSheet());
        }
        savedOrder = sheetOrder();
        page = Objects.requireNonNull(first);
        active().getInk().setImage(first);
        cached.add(active());
    }

    public PrintResolution resolution(int index) {
        return sheets.get(index).getResolution();
    }

    public void loadInfo(NotebookInfo metadata) {
        info = metadata.withId(Objects.requireNonNullElse(metadata.getId(), getId()));
    }

    public UUID getId() {
        return info.getId();
    }

    public void setId(UUID id) {
        info = info.withId(Objects.requireNonNull(id));
    }

    public void loadPapers(NotebookPaper presets) {
        defaultPaper = presets.getDefaultPaper();
        for (int index = 0; index < sheets.size(); index++) {
            sheets.get(index).setPaper(presets.getOverrides().get(index));
        }
    }

    private NotebookSheet active() {
        return sheets.get(current);
    }

    public Paper paper(int index) {
        return Objects.requireNonNullElse(sheets.get(index).getPaper(), defaultPaper);
    }

    public void attachLayers(List<TiffPage> pages) {
        for (int index = 0; index < pages.size(); index++) {
            NotebookSheet sheet = sheets.get(index);
            TiffPage layer = pages.get(index);
            sheet.setPaperName(layer.getPaperName());
            sheet.setResolution(layer.getResolution());
            sheet.setDensity(layer.getDensity() == NEW_PAGE_DENSITY ? NEW_PAGE_DENSITY : 1);
            sheet.getInk().setStored(new StoredPage(source, index, layer.getInk()));
            sheet.getBackground().setStored(directory(index, layer.getBackground()));
            sheet.getOriginal().setStored(directory(index, layer.getOriginal()));
            sheet.setPlacement(Objects.requireNonNullElse(layer.getPlacement(), ImagePlacement.FIT));
        }
    }

    private StoredPage directory(int index, long offset) {
        return offset == 0 ? null : new StoredPage(source, index, offset);
    }

    public JpegPaper encodedBackground(int index, BufferedImage rendered) throws IOException {
        JpegPaper saved = JpegPaper.read(storedBackground(index));
        return saved == null ? JpegPaper.encode(rendered) : saved;
    }

    public StoredPage storedBackground(int index) {
        return sheets.get(index).getBackground().getStored();
    }

    public BufferedImage cachedBackground(int index) {
        return index == current ? visiblePaper : null;
    }

    public BufferedImage readBackground(int index) throws IOException {
        return sheets.get(index).getBackground().read();
    }

    public String paperName(int index) {
        return sheets.get(index).getPaperName();
    }

    public ImagePlacement placement(int index) {
        return sheets.get(index).getPlacement();
    }

    public BufferedImage readOriginal(int index) throws IOException {
        StoredPage stored = sheets.get(index).getOriginal().getStored();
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
        SheetLayer prepared = sheet.getOriginal();
        prepared.change(original);
        BufferedImage display;
        try {
            prepared.stage(true);
            prepared.setImage(null);
            sheet.getBackground().changeBackground(paper, original, prepared);
            display = sheet.getBackground().prepareBackground();
            appendBlank(sheet, paper.getWidth(), paper.getHeight(), density, resolution);
        } catch (IOException | RuntimeException failure) {
            sheet.release();
            throw failure;
        }
        sheet.setPaper(Paper.IMAGE);
        sheet.setPlacement(placement);
        visiblePaper = display;
        documentRevision = ++sequence;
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
        if (sheet.getOriginal().getStored() == null) {
            sheet.getOriginal().change(original);
            sheet.getOriginal().stage(true);
            sheet.getOriginal().setImage(null);
        }
        SheetLayer background = new SheetLayer();
        background.changeBackground(rendered, original, sheet.getOriginal());
        visiblePaper = background.prepareBackground();
        sheet.getBackground().release();
        sheet.setBackground(background);
        sheet.setPlacement(placement);
        documentRevision = ++sequence;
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
        if (defaultPaper != preset || sheets.stream().anyMatch(sheet -> sheet.getPaper() != null && sheet.getPaper() != preset)) {
            defaultPaper = preset;
            sheets.forEach(NotebookSheet::clearPaper);
            visiblePaper = null;
            documentRevision = ++sequence;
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
            BufferedImage display = edit.prepare(sheet);
            edit.exchange(sheet);
            if (sheet == active()) {
                visiblePaper = display;
            }
        } catch (IOException | RuntimeException failure) {
            edit.release();
            throw failure;
        }
        remember(new NotebookEdit(sheet, null, edit, -1));
    }

    public BufferedImage cachedPage(int index) {
        return sheets.get(index).getInk().getImage();
    }

    public int pageCount() {
        return sheets.size();
    }

    public int currentIndex() {
        return current;
    }

    public boolean isModified() {
        if (documentRevision != savedDocumentRevision || gesture != null || sheets.size() != savedOrder.size()) {
            return true;
        }
        for (int index = 0; index < sheets.size(); index++) {
            NotebookSheet sheet = sheets.get(index);
            if (sheet.isModified() || sheet.getIdentity() != savedOrder.get(index)) {
                return true;
            }
        }
        return false;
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
            active().getInk().change(page);
        } else if (page.getColorModel() instanceof java.awt.image.IndexColorModel
                || (pen.isErasing() && page.getTransparency() != java.awt.Transparency.TRANSLUCENT)) {
            page = RasterImages.withAlpha(page);
            active().getInk().change(page);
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
        InkEdit move = new InkEdit(active().getRevision(), ++sequence);
        move.prepareMove(target, source, dx, dy);
        applyPreparedEdit(target, move);
    }

    public void clearInk() {
        clearInk(page.getRaster().getBounds());
    }

    public void clearInk(Rectangle area) {
        finishGesture();
        BufferedImage target = editableInk();
        InkEdit clear = new InkEdit(active().getRevision(), ++sequence);
        clear.prepareClear(target, area);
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
        if (!edit.isEmpty()) {
            edit.applyResident(target, true);
            page = target;
            active().getInk().change(target);
            commitEdit(edit);
        }
    }

    public void beginGesture() {
        finishGesture();
        gesture = new InkEdit(active().getRevision(), ++sequence);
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
        sheet.getInk().change(page);
        sheet.setRevision(edit.getAfter());
        remember(new NotebookEdit(sheet, edit, null, -1));
    }

    private void remember(NotebookEdit step) {
        for (NotebookEdit abandoned : redo) {
            discardEdit(abandoned);
        }
        redo.clear();
        undo.addLast(step);
        if (undo.size() > HISTORY_DEPTH) {
            NotebookEdit expired = undo.removeFirst();
            if (expired.isDeletion()) {
                historyWorker.execute(expired.getSheet()::release);
            } else {
                discardEdit(expired);
            }
        }

        // New edits clear Redo. Undo/Redo only transfer the same steps and never
        // promote staged rasters, so the combined budget is unchanged by replay.
        long resident = 64 * 1024; // Small history records, queues and archive descriptors.
        for (NotebookEdit candidate : undo) {
            if (candidate.getInk() != null) {
                resident += candidate.getInk().plannedResidentBytes();
            }
        }
        for (NotebookEdit candidate : undo) {
            if (resident <= HISTORY_BUDGET) {
                break;
            }
            if (candidate.getInk() != null) {
                long bytes = candidate.getInk().plannedResidentBytes();
                if (bytes > 0) {
                    candidate.getInk().spill(historyWorker);
                    resident -= bytes;
                }
            }
        }
    }

    private void discardEdit(NotebookEdit step) {
        if (step.getInk() != null) {
            step.getInk().discard(historyWorker);
        } else if (step.getPaper() != null) {
            historyWorker.execute(step.getPaper()::release);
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
        Deque<NotebookEdit> from = forward ? redo : undo;
        NotebookEdit step = from.peekLast();
        if (step == null) {
            return true;
        }
        if (step.getInk() == null || step.getSheet() != active()) {
            return false;
        }
        if (!step.getInk().applyResident(page, forward)) {
            return false;
        }
        finishInkReplay(step, forward);
        from.removeLast();
        (forward ? undo : redo).addLast(step);
        return true;
    }

    private void finishInkReplay(NotebookEdit step, boolean forward) {
        active().getInk().change(page);
        active().setRevision(forward ? step.getInk().getAfter() : step.getInk().getBefore());
    }

    public void undo() throws IOException {
        replay(false);
    }

    public void redo() throws IOException {
        replay(true);
    }

    private void replay(boolean forward) throws IOException {
        finishGesture();
        Deque<NotebookEdit> from = forward ? redo : undo;
        NotebookEdit step = from.peekLast();
        if (step == null) {
            return;
        }
        NotebookSheet sheet = step.getSheet();
        if (step.getPaper() != null) {
            BufferedImage display = step.getPaper().prepare(sheet);
            if (sheet != active()) {
                int index = sheets.indexOf(sheet);
                activate(index, readPage(index), display);
            } else {
                visiblePaper = display;
            }
            step.getPaper().exchange(sheet);
            warmNeighbors();
        } else if (step.getInk() != null) {
            if (sheet == active()) {
                step.getInk().prepareReplay(page, forward).accept(page);
            } else {
                int index = sheets.indexOf(sheet);
                BufferedImage target = readPage(index);
                BufferedImage background = preparePaper(index);
                Consumer<BufferedImage> apply = step.getInk().prepareReplay(target, forward);
                activate(index, target, background);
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

    private void restoreSheet(NotebookEdit step) throws IOException {
        NotebookSheet sheet = step.getSheet();
        int index = step.getRemovedIndex();
        BufferedImage ink = sheet.getInk().read();
        BufferedImage background = sheet.getPaper() == Paper.IMAGE ? sheet.getBackground().prepareBackground() : null;
        sheets.add(index, sheet);
        try {
            activate(index, ink, background);
        } catch (IOException failure) {
            sheets.remove(index);
            throw failure;
        }
        warmNeighbors();
    }

    public void deletePage(int index) throws IOException {
        NotebookSheet sheet = sheets.get(index);
        removeSheet(index);
        remember(new NotebookEdit(sheet, null, null, index));
    }

    private void removeSheet(int index) throws IOException {
        if (sheets.size() == 1) {
            throw new IllegalStateException("The notebook must contain at least one page.");
        }
        finishGesture();
        NotebookSheet sheet = sheets.get(index);
        Paper preset = paper(index);
        sheet.getInk().stage(true);
        sheet.getBackground().stagePaper();
        sheet.getOriginal().stagePaper();
        int neighbor = index + 1 < sheets.size() ? index + 1 : index - 1;
        select(neighbor);
        sheets.remove(index);
        current = Math.min(index, sheets.size() - 1);
        sheet.setPaper(preset);
        cached.remove(sheet);
        sheet.getInk().setImage(null);
        sheet.getBackground().setImage(null);
    }

    public BufferedImage readPage(int index) throws IOException {
        return sheets.get(index).getInk().read();
    }

    public StoredPage storedPage(int index) {
        return sheets.get(index).getInk().getStored();
    }

    public void select(int index) throws IOException {
        BufferedImage next = readPage(index);
        activate(index, next, preparePaper(index));
        warmNeighbors();
    }

    private BufferedImage preparePaper(int index) throws IOException {
        return paper(index) == Paper.IMAGE ? sheets.get(index).getBackground().prepareBackground() : null;
    }

    public void appendWithSamePaper() throws IOException {
        Paper preset = paper(current);
        if (preset != Paper.IMAGE) {
            append();
            if (preset != defaultPaper) {
                active().setPaper(preset);
            }
            return;
        }

        int factor = appendFactor();
        int width = page.getWidth() * factor;
        int height = page.getHeight() * factor;
        ImagePlacement placement = placement(current);
        if (factor != 1) {
            try {
                placement = new ImagePlacement(Math.multiplyExact(placement.getX(), factor),
                        Math.multiplyExact(placement.getY(), factor), placement.getScale(), placement.getOpacity());
            } catch (ArithmeticException failure) {
                throw new IOException(I18n.text("error.backgroundOffset"), failure);
            }
        }
        NotebookSheet copy = new NotebookSheet();
        copy.setPaperName(paperName(current));
        if (factor != 1) {
            BufferedImage original = readOriginal(current);
            BufferedImage paper = PaperRenderer.renderImage(original, width, height, placement);
            appendImageSheet(copy, original, paper, density(current) * factor, resolution(current), placement);
            return;
        }

        NotebookSheet source = active();
        BufferedImage display = visiblePaper;
        copy.setPaper(Paper.IMAGE);
        copy.setPlacement(placement);
        try {
            copy.getBackground().setStored(source.getBackground().stagePaper());
            copy.getOriginal().setStored(source.getOriginal().stagePaper());
            appendBlank(copy, width, height, density(current), resolution(current));
        } catch (IOException | RuntimeException failure) {
            copy.release();
            throw failure;
        }
        visiblePaper = display;
        documentRevision = ++sequence;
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
        appendBlank(new NotebookSheet(), size.getWidth(), size.getHeight(), NEW_PAGE_DENSITY, PrintResolution.dpi(size.getDpi()));
    }

    private void appendBlank(NotebookSheet sheet, int width, int height, int density, PrintResolution resolution) throws IOException {
        BufferedImage blank = RasterImages.blank(width, height);
        sheet.setDensity(density);
        sheet.setResolution(resolution);
        sheets.add(sheet);
        int index = sheets.size() - 1;
        try {
            activate(index, blank, null);
        } catch (IOException failure) {
            sheets.removeLast();
            throw failure;
        }
    }

    private void activate(int index, BufferedImage next, BufferedImage display) throws IOException {
        finishGesture();
        List<NotebookSheet> neighbors = sheets.subList(Math.max(0, index - 1), Math.min(sheets.size(), index + 2));
        Set<NotebookSheet> evicted = new HashSet<>(cached);
        evicted.removeAll(neighbors);
        for (NotebookSheet sheet : evicted) {
            sheet.getInk().stage(false);
        }
        // The previously active sheet may have shifted during a deletion or Undo.
        NotebookSheet selected = sheets.get(index);
        for (NotebookSheet sheet : cached) {
            SheetLayer background = sheet.getBackground();
            if (sheet != selected && background.getImage() != null) {
                background.stage(false);
                background.setImage(null);
            }
        }
        for (NotebookSheet sheet : evicted) {
            sheet.getInk().setImage(null);
        }
        cached.removeAll(evicted);
        current = index;
        visiblePaper = display;
        page = next;
        active().getInk().setImage(next);
        cached.add(active());
    }

    public void warmNeighbors() {
        for (int neighbor : new int[]{current - 1, current + 1}) {
            if (neighbor >= 0 && neighbor < sheets.size() && cachedPage(neighbor) == null) {
                try {
                    BufferedImage image = readPage(neighbor);
                    NotebookSheet sheet = sheets.get(neighbor);
                    sheet.getInk().setImage(image);
                    cached.add(sheet);
                } catch (IOException ignored) {
                    // An unreadable neighbor is reported if the user selects it.
                }
            }
        }
    }

    private List<Object> sheetOrder() {
        return sheets.stream()
                     .map(NotebookSheet::getIdentity)
                     .toList();
    }

    public boolean matchesSnapshot(Notebook snapshot) {
        if (gesture != null || documentRevision != snapshot.documentRevision || sheets.size() != snapshot.sheets.size()) {
            return false;
        }
        for (int index = 0; index < sheets.size(); index++) {
            NotebookSheet sheet = sheets.get(index);
            NotebookSheet saved = snapshot.sheets.get(index);
            if (sheet.getIdentity() != saved.getIdentity() || sheet.getRevision() != saved.getRevision()) {
                return false;
            }
        }
        return true;
    }

    /** Run on the writer before replacing a file shared with other snapshots. */
    public void pinSource() throws IOException {
        if (source != null) {
            source.pin();
        }
    }

    /** Mark the captured revision. A later edit may have moved or removed any of its sheets. */
    public void acceptSavedSnapshot(Notebook snapshot, Executor cleanup) {
        List<Runnable> retired = new ArrayList<>();
        Executor defer = retired::add;
        replaceSource(snapshot.source, defer);
        setId(snapshot.getId());
        savedOrder = snapshot.savedOrder;
        savedDocumentRevision = snapshot.documentRevision;

        Map<Object, NotebookSheet> revisions = new HashMap<>();
        for (NotebookSheet sheet : snapshot.sheets) {
            revisions.put(sheet.getIdentity(), sheet);
        }
        Set<NotebookSheet> currentSheets = new HashSet<>(sheets);
        for (NotebookEdit edit : undo) {
            if (edit.isDeletion()) {
                currentSheets.add(edit.getSheet());
            }
        }
        for (NotebookSheet sheet : currentSheets) {
            NotebookSheet saved = revisions.get(sheet.getIdentity());
            if (saved == null) {
                continue;
            }
            sheet.markSaved(saved.getRevision());
            if (sheet != active() || gesture == null) {
                sheet.getInk().acceptSavedLayer(saved.getInk(), defer);
            }
            sheet.getBackground().acceptSavedLayer(saved.getBackground(), defer);
            sheet.getOriginal().acceptSavedLayer(saved.getOriginal(), defer);
        }
        if (!retired.isEmpty()) {
            cleanup.execute(() -> retired.forEach(Runnable::run));
        }
    }

    public void savedTo(Path target) throws IOException {
        savedTo(target, TiffLayers.read(target));
    }

    public void savedTo(Path target, List<TiffPage> pages) {
        try (TiffGeneration generation = new TiffGeneration(target)) {
            savedTo(generation, pages);
        }
    }

    public void savedTo(TiffGeneration generation, List<TiffPage> pages) {
        finishGesture();
        replaceSource(generation);
        attachLayers(pages);
        savedOrder = sheetOrder();
        for (NotebookSheet sheet : sheets) {
            sheet.markSaved(sheet.getRevision());
            sheet.getInk().releaseTemporary();
            sheet.getBackground().releaseTemporary();
            sheet.getOriginal().releaseTemporary();
        }
        savedDocumentRevision = documentRevision;
    }

    private void replaceSource(TiffGeneration generation) {
        replaceSource(generation, Runnable::run);
    }

    private void replaceSource(TiffGeneration generation, Executor cleanup) {
        if (source != generation) {
            if (source != null) {
                cleanup.execute(source::close);
            }
            source = generation == null ? null : generation.retain();
        }
    }

    @Override
    public void close() {
        for (Deque<NotebookEdit> stack : List.of(undo, redo)) {
            for (NotebookEdit step : stack) {
                discardEdit(step);
            }
        }
        historyWorker.close();
        replaceSource(null);
        sheets.forEach(NotebookSheet::release);
        undo.stream()
            .filter(NotebookEdit::isDeletion)
            .map(NotebookEdit::getSheet)
            .forEach(NotebookSheet::release);
        undo.clear();
        redo.clear();
        cached.clear();
        sheets.clear();
        savedOrder = List.of();
        page = null;
        visiblePaper = null;
        gesture = null;
    }
}
