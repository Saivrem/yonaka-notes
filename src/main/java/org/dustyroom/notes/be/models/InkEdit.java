package org.dustyroom.notes.be.models;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.image.WritableRaster;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.dustyroom.notes.be.services.InkMove;
import org.dustyroom.notes.be.utils.RasterImages;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Pixel changes for one gesture, clear or move. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class InkEdit {
    static final int TILE = 32;
    @Getter(AccessLevel.PACKAGE)
    private final long before;
    @Getter(AccessLevel.PACKAGE)
    private final long after;
    private volatile Map<Long, InkTile> tiles = new HashMap<>();
    private long bytes;
    private long lastKey = -1;
    private volatile boolean spilling;
    private volatile boolean discarded;
    private volatile InkArchive archive;

    void capture(BufferedImage page, int x, int y) {
        int left = x / TILE * TILE;
        int top = y / TILE * TILE;
        long key = (long) top * page.getWidth() + left;
        if (key == lastKey) {
            return;
        }
        lastKey = key;
        if (!tiles.containsKey(key)) {
            InkTile tile = new InkTile(page, left, top);
            tiles.put(key, tile);
        }
    }

    boolean finish(BufferedImage page) {
        tiles.values().removeIf(tile -> {
            tile.setAfter(tile.copy(page));
            if (Objects.deepEquals(tile.samples(tile.getBefore()), tile.samples(tile.getAfter()))) {
                return true;
            }
            bytes += tile.bytes();
            return false;
        });
        return !tiles.isEmpty();
    }

    void prepareClear(BufferedImage page, Rectangle region) {
        WritableRaster alpha = page.getAlphaRaster();
        double[] row = new double[TILE];
        Rectangle area = region.intersection(page.getRaster().getBounds());
        for (int y = area.y; y < area.getMaxY(); y += TILE) {
            for (int x = area.x; x < area.getMaxX(); x += TILE) {
                int width = Math.min(TILE, area.x + area.width - x);
                int height = Math.min(TILE, area.y + area.height - y);
                if (!hasInk(alpha, x, y, width, height, row)) {
                    continue;
                }
                InkTile tile = new InkTile(page, x, y, width, height);
                WritableRaster blank = page.getColorModel().createCompatibleWritableRaster(width, height);
                tile.setAfter(new BufferedImage(page.getColorModel(), blank, page.isAlphaPremultiplied(), null));
                bytes += tile.bytes();
                tiles.put((long) y * page.getWidth() + x, tile);
            }
        }
    }

    private static boolean hasInk(WritableRaster alpha, int x, int y, int width, int height, double[] row) {
        for (int dy = 0; dy < height; dy++) {
            alpha.getSamples(x, y + dy, width, 1, 0, row);
            for (int i = 0; i < width; i++) {
                if (row[i] != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    // Prepare against the unchanged page so overlapping moves always read the original ink.
    void prepareMove(BufferedImage page, Rectangle source, int dx, int dy) {
        Rectangle destination = new Rectangle(source);
        destination.translate(dx, dy);
        destination = destination.intersection(page.getRaster().getBounds());
        prepareTiles(page, source, source, destination, dx, dy, false);
        prepareTiles(page, destination, source, destination, dx, dy, true);
    }

    private void prepareTiles(BufferedImage page, Rectangle area, Rectangle source, Rectangle destination,
                              int dx, int dy, boolean skipSourceTiles) {
        if (area.isEmpty()) {
            return;
        }
        for (int y = area.y / TILE * TILE; y < area.getMaxY(); y += TILE) {
            for (int x = area.x / TILE * TILE; x < area.getMaxX(); x += TILE) {
                if (skipSourceTiles && source.intersects(x, y, TILE, TILE)) {
                    continue;
                }
                InkTile tile = new InkTile(page, x, y);
                Rectangle bounds = new Rectangle(x, y, tile.getWidth(), tile.getHeight());
                tile.setAfter(InkMove.render(page, bounds, source, destination, dx, dy));
                if (!Objects.deepEquals(tile.samples(tile.getBefore()), tile.samples(tile.getAfter()))) {
                    tiles.put((long) y * page.getWidth() + x, tile);
                    bytes += tile.bytes();
                }
            }
        }
    }

    // Includes both pixel buffers plus a conservative allowance for the two BufferedImages,
    // rasters, sample models, buffers, map node and key measured on JDK 25.
    long plannedResidentBytes() {
        if (spilling) {
            return 0;
        }
        Map<Long, InkTile> resident = tiles;
        if (resident == null) {
            return 0;
        }
        return bytes + 1536L * resident.size();
    }

    boolean isEmpty() {
        return tiles.isEmpty();
    }

    InkArchive writeArchive() throws IOException {
        return InkArchive.write(tiles.values());
    }

    void spill(Executor worker) {
        spilling = true;
        worker.execute(() -> {
            try {
                if (!discarded) {
                    InkArchive written = writeArchive();
                    archive = written;
                    tiles = null;
                }
            } catch (IOException | RuntimeException failure) {
                System.getLogger(InkEdit.class.getName()).log(System.Logger.Level.WARNING,
                        "Could not stage undo data. Keeping the edit in memory.", failure);
            } finally {
                spilling = false;
            }
        });
    }

    void discard(Executor worker) {
        discarded = true;
        if (spilling || archive != null) {
            worker.execute(() -> {
                if (archive != null) {
                    archive.close();
                }
            });
        }
    }

    boolean applyResident(BufferedImage page, boolean forward) {
        Map<Long, InkTile> resident = tiles;
        if (resident == null) {
            return false;
        }
        applyTiles(page, forward, resident);
        return true;
    }

    private static void applyTiles(BufferedImage page, boolean forward, Map<Long, InkTile> resident) {
        for (InkTile tile : resident.values()) {
            applyTile(page, tile.getX(), tile.getY(), forward ? tile.getAfter() : tile.getBefore());
        }
    }

    Consumer<BufferedImage> prepareReplay(BufferedImage page, boolean forward) throws IOException {
        Map<Long, InkTile> resident = tiles;
        if (resident != null) {
            return target -> applyTiles(target, forward, resident);
        }
        return archive.read(page, forward);
    }

    static void applyTile(BufferedImage page, int x, int y, BufferedImage source) {
        if (RasterImages.isGray(source) && !RasterImages.isGray(page)) {
            source = RasterImages.colorizeGray(source);
        } else if (!source.getColorModel().hasAlpha() && page.getColorModel().hasAlpha()) {
            source = RasterImages.withAlpha(source);
        }
        page.getRaster().setRect(x, y, source.getRaster());
    }
}
