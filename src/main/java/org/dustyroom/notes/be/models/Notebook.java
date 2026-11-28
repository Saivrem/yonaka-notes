package org.dustyroom.notes.be.models;

import org.dustyroom.notes.be.i18n.I18n;
import java.util.UUID;
import org.dustyroom.notes.be.services.PaperRenderer;
import java.util.List;
import org.dustyroom.notes.be.io.TiffLayers;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.io.TiffWriter;
import org.dustyroom.notes.be.services.InkPen;
import org.dustyroom.notes.be.utils.RasterImages;

public final class Notebook implements AutoCloseable {
    public static final int NEW_PAGE_DENSITY = 2;
    private final Set<Integer> densePages = new HashSet<>();
    private final Map<Integer, PrintResolution> resolutions = new HashMap<>();
    private UUID id = UUID.randomUUID();
    private final Map<Integer, Paper> papers = new HashMap<>();
    private Paper defaultPaper = Paper.PLAIN;
    private List<TiffLayers.Page> layout = List.of();
    private final Map<Integer, StoredPage> backgrounds = new HashMap<>();
    private final Map<Integer, BufferedImage> backgroundCache = new HashMap<>();
    private final Map<Integer, StoredPage> stagedBackgrounds = new HashMap<>();
    private final Map<Integer, StoredPage> originals = new HashMap<>();
    private final Map<Integer, StoredPage> stagedOriginals = new HashMap<>();
    private final Map<Integer, ImagePlacement> placements = new HashMap<>();
    private Path source;
    private int count;
    private int current;
    private volatile BufferedImage page;
    private boolean modified;
    static final long HISTORY_LIMIT = 32L * 1024 * 1024;
    private final Map<Integer, InkHistory> histories = new HashMap<>();
    private long sequence;
    private InkHistory.Edit gesture;
    private final Map<Integer, BufferedImage> cache = new HashMap<>();
    private final Map<Integer, StoredPage> staged = new HashMap<>();
    private final Set<Integer> dirty = new HashSet<>();

    public Notebook(BufferedImage page) {
        this(null, 1, page);
        dirty.add(0);
    }

    public static Notebook blank(int width, int height) {
        Notebook notebook = new Notebook(RasterImages.blank(Math.multiplyExact(width, NEW_PAGE_DENSITY),
                Math.multiplyExact(height, NEW_PAGE_DENSITY)));
        notebook.densePages.add(0);
        return notebook;
    }

    public int density(int index) {
        return densePages.contains(index) ? NEW_PAGE_DENSITY : 1;
    }

    public Notebook(Path source, int count, BufferedImage first) {
        this.source = source;
        this.count = count;
        page = Objects.requireNonNull(first);
        cache.put(0, first);
    }

    public PrintResolution resolution(int index) {
        return resolutions.get(index);
    }

    public UUID id() {
        return id;
    }

    public void setId(UUID id) {
        this.id = Objects.requireNonNull(id);
    }

    public void loadPapers(NotebookPaper presets) {
        papers.clear();
        defaultPaper = presets.defaultPaper();
        papers.putAll(presets.overrides());
    }

    public Paper paper(int index) {
        return papers.getOrDefault(index, defaultPaper);
    }

    public void attachLayers(List<TiffLayers.Page> pages) {
        layout = pages;
        originals.clear();
        placements.clear();
        densePages.clear();
        resolutions.clear();
        backgrounds.clear();
        for (int i = 0; i < pages.size(); i++) {
            TiffLayers.Page layer = pages.get(i);
            if (layer.resolution() != null) {
                resolutions.put(i, layer.resolution());
            }
            if (layer.density() == NEW_PAGE_DENSITY) {
                densePages.add(i);
            }
            if (layer.original() != 0) {
                originals.put(i, new StoredPage(source, i, layer.original()));
                placements.put(i, layer.placement());
            }
            long offset = layer.background();
            if (offset != 0) {
                backgrounds.put(i, new StoredPage(source, i, offset));
            }
        }
    }

    public Paper defaultPaper() {
        return defaultPaper;
    }

    public StoredPage storedBackground(int index) {
        return backgrounds.get(index);
    }

    public BufferedImage cachedBackground(int index) {
        return backgroundCache.get(index);
    }

    public BufferedImage readBackground(int index) throws IOException {
        BufferedImage image = cachedBackground(index);
        StoredPage stored = storedBackground(index);
        return image == null && stored != null ? stored.read(0) : image;
    }

    public ImagePlacement placement(int index) {
        return placements.getOrDefault(index, ImagePlacement.FIT);
    }

    public BufferedImage readOriginal(int index) throws IOException {
        StoredPage stored = originals.get(index);
        if (stored != null) {
            return stored.read(0);
        }
        // Notebooks saved before adjustable paper carry the original fitted sheet.
        return readBackground(index);
    }

    public void fitImagePaper(BufferedImage original) throws IOException {
        installImage(original, false);
    }

    private void installImage(BufferedImage original, boolean append) throws IOException {
        // TIFF palettes have no per-entry alpha. Expand transparent palettes before storing the source.
        if (original.getColorModel() instanceof java.awt.image.IndexColorModel palette && palette.hasAlpha()) {
            original = palette.convertToIntDiscrete(original.getRaster(), false);
        }
        int index = append ? count : current;
        int width = append ? original.getWidth() : page.getWidth();
        int height = append ? original.getHeight() : page.getHeight();
        BufferedImage paper = PaperRenderer.fitImage(original, width, height);
        stage(index, original, stagedOriginals);
        if (append) {
            appendBlank(width, height, NEW_PAGE_DENSITY, null);
        }
        setImagePaper(paper);
        originals.put(index, stagedOriginals.get(index));
    }

    public void adjustImage(BufferedImage original, ImagePlacement placement) throws IOException {
        if (paper(current) != Paper.IMAGE) {
            throw new IllegalStateException("Page has no image background");
        }
        if (placement(current).equals(placement)) {
            return;
        }
        BufferedImage rendered = PaperRenderer.renderImage(original, page.getWidth(), page.getHeight(), placement);
        if (!originals.containsKey(current)) {
            stage(current, original, stagedOriginals);
            originals.put(current, stagedOriginals.get(current));
        }
        placements.put(current, placement);
        backgrounds.remove(current);
        backgroundCache.put(current, rendered);
        modified = true;
    }

    public void setImagePaper(BufferedImage image) {
        if (image.getWidth() != page.getWidth() || image.getHeight() != page.getHeight()) {
            throw new IllegalArgumentException("Background must match the sheet dimensions");
        }
        originals.remove(current);
        placements.remove(current);
        papers.put(current, Paper.IMAGE);
        backgrounds.remove(current);
        backgroundCache.put(current, image);
        modified = true;
    }

    public void applyPaper(Paper preset) {
        if (preset == Paper.IMAGE) {
            throw new IllegalArgumentException("An image is specific to its sheet");
        }
        boolean changed = defaultPaper != preset || papers.values().stream().anyMatch(paper -> paper != preset);
        if (changed) {
            defaultPaper = preset;
            originals.clear();
            placements.clear();
            papers.clear();
            backgrounds.clear();
            backgroundCache.clear();
            modified = true;
        }
    }

    public void setPaper(int index, Paper preset) {
        if (preset == Paper.IMAGE) {
            throw new IllegalArgumentException("Use setImagePaper to supply the background");
        }
        if (paper(index) != preset) {
            originals.remove(index);
            placements.remove(index);
            papers.put(index, preset);
            backgrounds.remove(index);
            backgroundCache.remove(index);
            modified = true;
        }
    }

    public BufferedImage cachedPage(int index) {
        return cache.get(index);
    }

    public BufferedImage page() {
        return page;
    }

    public int pageCount() {
        return count;
    }

    public int currentIndex() {
        return current;
    }

    public boolean isModified() {
        return modified || gesture != null || histories.values()
                .stream()
                .anyMatch(history -> history.revision != history.saved);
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
            cache.put(current, page);
        } else if (page.getColorModel() instanceof java.awt.image.IndexColorModel
                || (pen.isErasing() && page.getTransparency() != java.awt.Transparency.TRANSLUCENT)) {
            page = RasterImages.withAlpha(page);
            cache.put(current, page);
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
        InkHistory history = histories.computeIfAbsent(current, index -> new InkHistory());
        InkHistory.Edit move = new InkHistory.Edit(history.revision, ++sequence);
        move.prepareMove(target, source, dx, dy);
        applyPreparedEdit(target, move);
    }

    public void clearInk() {
        finishGesture();
        BufferedImage target = editableInk();
        InkHistory history = histories.computeIfAbsent(current, index -> new InkHistory());
        InkHistory.Edit clear = new InkHistory.Edit(history.revision, ++sequence);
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

    private void applyPreparedEdit(BufferedImage target, InkHistory.Edit edit) {
        if (!edit.tiles.isEmpty()) {
            edit.apply(target, true);
            page = target;
            cache.put(current, target);
            commitEdit(edit);
        }
    }

    public void beginGesture() {
        finishGesture();
        InkHistory history = histories.computeIfAbsent(current, index -> new InkHistory());
        gesture = new InkHistory.Edit(history.revision, ++sequence);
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

    private void commitEdit(InkHistory.Edit edit) {
        histories.get(current).commit(edit);
        dirty.add(current);
        // Even a move larger than the normal budget must remain undoable in one step.
        long limit = Math.max(HISTORY_LIMIT, histories.get(current).undo.peekLast() == edit ? edit.bytes : 0);
        while (historyBytes() > limit) {
            histories.values()
                     .stream()
                     .filter(history -> history.undo.peekLast() != edit || history.undo.size() > 1)
                     .filter(history -> history.bytes > 0)
                     .max(java.util.Comparator.comparingLong(history -> history.bytes))
                     .orElseThrow()
                     .trim();
        }
    }

    long historyBytes() {
        return histories.values()
                        .stream()
                        .mapToLong(history -> history.bytes)
                        .sum();
    }

    public boolean canUndo() {
        InkHistory history = histories.get(current);
        return history != null && !history.undo.isEmpty();
    }

    public boolean canRedo() {
        InkHistory history = histories.get(current);
        return history != null && !history.redo.isEmpty();
    }

    public void undo() {
        finishGesture();
        if (canUndo()) {
            InkHistory history = histories.get(current);
            InkHistory.Edit edit = history.undo.removeLast();
            edit.apply(page, false);
            history.redo.addLast(edit);
            history.revision = edit.before;
            dirty.add(current);
        }
    }

    public void redo() {
        finishGesture();
        if (!canRedo()) {
            return;
        }
        InkHistory history = histories.get(current);
        InkHistory.Edit edit = history.redo.removeLast();
        edit.apply(page, true);
        history.undo.addLast(edit);
        history.revision = edit.after;
        dirty.add(current);
    }

    public BufferedImage readPage(int index) throws IOException {
        Objects.checkIndex(index, count);
        BufferedImage image = cache.get(index);
        if (image != null) {
            return image;
        }
        return storedPage(index).read(0);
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
        StoredPage temporary = staged.get(index);
        if (temporary != null) {
            return temporary;
        }
        return new StoredPage(source, index, layout.get(index).ink());
    }

    public void select(int index) throws IOException {
        BufferedImage next = readPage(index);
        BufferedImage background = readBackground(index);
        activate(index, next);
        if (background != null) {
            backgroundCache.put(index, background);
        }
        warmNeighbors();
    }

    public void appendWithSamePaper() throws IOException {
        Paper preset = paper(current);
        if (preset != Paper.IMAGE) {
            append();
            setPaper(current, preset);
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

        stage(count, original, stagedOriginals);
        appendBlank(width, height, density(current) * factor, resolution(current));
        setImagePaper(paper);
        originals.put(current, stagedOriginals.get(current));
        placements.put(current, placement);
    }

    public void append() throws IOException {
        int factor = appendFactor();
        appendBlank(page.getWidth() * factor, page.getHeight() * factor, density(current) * factor, resolution(current));
    }

    private int appendFactor() throws IOException {
        int factor = resolution(current) == null ? NEW_PAGE_DENSITY / density(current) : 1;
        if ((long) page.getWidth() * page.getHeight() > Integer.MAX_VALUE / (factor * factor)) {
            throw new IOException(I18n.text("error.resolutionLimit"));
        }
        return factor;
    }

    public void appendImage(BufferedImage paper) throws IOException {
        installImage(paper, true);
    }

    public void append(SheetSize size) throws IOException {
        appendBlank(size.width(), size.height(), NEW_PAGE_DENSITY, PrintResolution.dpi(size.dpi()));
    }

    private void appendBlank(int width, int height, int density, PrintResolution resolution) throws IOException {
        BufferedImage blank = RasterImages.blank(width, height);
        activate(count, blank);
        if (density == NEW_PAGE_DENSITY) {
            densePages.add(current);
        }
        if (resolution != null) {
            resolutions.put(current, resolution);
        }
        count++;
        dirty.add(current);
        modified = true;
    }

    private void activate(int index, BufferedImage next) throws IOException {
        finishGesture();
        for (int cached : Set.copyOf(cache.keySet())) {
            if (Math.abs(cached - index) <= 1) {
                continue;
            }
            if (dirty.contains(cached)) {
                stage(cached, cache.get(cached), staged);
                dirty.remove(cached);
            }
            if (paper(cached) == Paper.IMAGE && !backgrounds.containsKey(cached)) {
                stage(cached, backgroundCache.get(cached), stagedBackgrounds);
                backgrounds.put(cached, stagedBackgrounds.get(cached));
            }
        }
        backgroundCache.keySet().removeIf(cached -> Math.abs(cached - index) > 1);
        cache.keySet().removeIf(cached -> Math.abs(cached - index) > 1);
        cache.put(index, next);
        current = index;
        page = next;
    }

    public void warmNeighbors() {
        for (int neighbor : new int[]{current - 1, current + 1}) {
            if (neighbor >= 0 && neighbor < count && !cache.containsKey(neighbor)) {
                try {
                    BufferedImage image = readPage(neighbor);
                    BufferedImage background = readBackground(neighbor);
                    cache.put(neighbor, image);
                    if (background != null) {
                        backgroundCache.put(neighbor, background);
                    }
                } catch (IOException ignored) {
                    // An unreadable neighbor is reported if the user selects it.
                }
            }
        }
    }

    private void stage(int index, BufferedImage image, Map<Integer, StoredPage> storage) throws IOException {
        StoredPage previous = storage.get(index);
        Path file = previous == null ? Files.createTempFile("yonaka-page-", ".tif") : previous.file();
        try {
            long offset = TiffWriter.stageRaster(image, file);
            storage.put(index, new StoredPage(file, 0, offset));
        } catch (IOException | RuntimeException failure) {
            if (previous == null) {
                Files.deleteIfExists(file);
            }
            throw failure;
        }
    }

    public void savedTo(Path target) throws IOException {
        savedTo(target, TiffLayers.read(target));
    }

    public void savedTo(Path target, List<TiffLayers.Page> pages) {
        finishGesture();
        histories.values().forEach(history -> history.saved = history.revision);
        source = target;
        attachLayers(pages);
        dirty.clear();
        modified = false;
        clearStaging();
    }

    private void clearStaging() {
        clearStaging(staged);
        clearStaging(stagedBackgrounds);
        clearStaging(stagedOriginals);
    }

    private void clearStaging(Map<Integer, StoredPage> storage) {
        for (StoredPage entry : storage.values()) {
            Path file = entry.file();
            try {
                Files.deleteIfExists(file);
            } catch (IOException failure) {
                file.toFile().deleteOnExit();
            }
        }
        storage.clear();
    }

    @Override
    public void close() {
        clearStaging();
    }
}
