package org.dustyroom.notes.be.models;

import java.util.UUID;
import java.awt.Point;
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
    private UUID id = UUID.randomUUID();
    private final Map<Integer, Paper> papers = new HashMap<>();
    private Paper defaultPaper = Paper.PLAIN;
    private Path source;
    private int count;
    private int current;
    private volatile BufferedImage page;
    private boolean modified;
    private final Map<Integer, BufferedImage> cache = new HashMap<>();
    private final Map<Integer, Path> staged = new HashMap<>();
    private final Set<Integer> dirty = new HashSet<>();

    public Notebook(BufferedImage page) {
        this(null, 1, page);
        dirty.add(0);
    }

    public Notebook(Path source, int count, BufferedImage first) {
        this.source = source;
        this.count = count;
        page = Objects.requireNonNull(first);
        cache.put(0, first);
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

    public void setPaper(int index, Paper preset) {
        papers.put(index, preset);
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
        return modified;
    }

    public void draw(Point start, Point end, int width) {
        draw(start, end, width, width);
    }

    public void draw(Point start, Point end, double startWidth, double endWidth) {
        InkPen.draw(page, start, end, startWidth, endWidth);
        dirty.add(current);
        modified = true;
    }

    public void erase(Point start, Point end, int width) {
        erase(start, end, width, width);
    }

    public void erase(Point start, Point end, double startWidth, double endWidth) {
        if (!page.getColorModel().hasAlpha() || page.getColorModel().getTransparency() != java.awt.Transparency.TRANSLUCENT) {
            page = RasterImages.withAlpha(page);
            cache.put(current, page);
        }
        InkPen.erase(page, start, end, startWidth, endWidth);
        dirty.add(current);
        modified = true;
    }

    public BufferedImage readPage(int index) throws IOException {
        Objects.checkIndex(index, count);
        BufferedImage image = cache.get(index);
        if (image != null) {
            return image;
        }
        return storedPage(index).read(0);
    }

    public record StoredPage(Path file, int index) {
        public BufferedImage read(int previewSize) throws IOException {
            return TiffReader.read(file, index, previewSize);
        }
    }

    public StoredPage storedPage(int index) {
        Path temporary = staged.get(index);
        if (temporary != null) {
            return new StoredPage(temporary, 0);
        }
        return new StoredPage(source, index);
    }

    public void select(int index) throws IOException {
        BufferedImage next = readPage(index);
        activate(index, next);
        warmNeighbors();
    }

    public void append() throws IOException {
        BufferedImage blank = RasterImages.blank(page.getWidth(), page.getHeight());
        activate(count, blank);
        count++;
        dirty.add(current);
        modified = true;
    }

    private void activate(int index, BufferedImage next) throws IOException {
        for (int cached : Set.copyOf(cache.keySet())) {
            if (Math.abs(cached - index) <= 1) {
                continue;
            }
            if (dirty.contains(cached)) {
                stage(cached);
            }
        }
        cache.keySet().removeIf(cached -> Math.abs(cached - index) > 1);
        cache.put(index, next);
        current = index;
        page = next;
    }

    public void warmNeighbors() {
        for (int neighbor : new int[]{current - 1, current + 1}) {
            if (neighbor >= 0 && neighbor < count && !cache.containsKey(neighbor)) {
                try {
                    cache.put(neighbor, readPage(neighbor));
                } catch (IOException ignored) {
                    // An unreadable neighbor is reported if the user selects it.
                }
            }
        }
    }

    private void stage(int index) throws IOException {
        Path file = staged.get(index);
        if (file == null) {
            file = Files.createTempFile("yonaka-page-", ".tif");
            try {
                TiffWriter.save(new Notebook(cache.get(index)), file);
            } catch (IOException | RuntimeException failure) {
                Files.deleteIfExists(file);
                throw failure;
            }
            staged.put(index, file);
        } else {
            TiffWriter.save(new Notebook(cache.get(index)), file);
        }
        dirty.remove(index);
    }

    public void savedTo(Path target) {
        source = target;
        dirty.clear();
        modified = false;
        clearStaging();
    }

    private void clearStaging() {
        for (Path file : staged.values()) {
            try {
                Files.deleteIfExists(file);
            } catch (IOException failure) {
                file.toFile().deleteOnExit();
            }
        }
        staged.clear();
    }

    @Override
    public void close() {
        clearStaging();
    }
}
