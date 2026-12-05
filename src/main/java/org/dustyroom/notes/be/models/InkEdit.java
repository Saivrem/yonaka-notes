package org.dustyroom.notes.be.models;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.image.DataBuffer;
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
import lombok.RequiredArgsConstructor;

/** Pixel changes for one gesture, clear or move. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class InkEdit {
    static final int TILE = 32;
    final long before;
    final long after;
    volatile Map<Long, Tile> tiles = new HashMap<>();
    long bytes;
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
            Tile tile = new Tile(page, left, top);
            tiles.put(key, tile);
        }
    }

    boolean finish(BufferedImage page) {
        tiles.values().removeIf(tile -> {
            tile.after = tile.copy(page);
            if (Objects.deepEquals(tile.samples(tile.before), tile.samples(tile.after))) {
                return true;
            }
            bytes += tile.bytes();
            return false;
        });
        return !tiles.isEmpty();
    }

    void prepareClear(BufferedImage page) {
        WritableRaster alpha = page.getAlphaRaster();
        double[] row = new double[TILE];
        for (int y = 0; y < page.getHeight(); y += TILE) {
            for (int x = 0; x < page.getWidth(); x += TILE) {
                int width = Math.min(TILE, page.getWidth() - x);
                int height = Math.min(TILE, page.getHeight() - y);
                if (!hasInk(alpha, x, y, width, height, row)) {
                    continue;
                }
                Tile tile = new Tile(page, x, y);
                WritableRaster blank = page.getColorModel().createCompatibleWritableRaster(width, height);
                tile.after = new BufferedImage(page.getColorModel(), blank, page.isAlphaPremultiplied(), null);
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
                Tile tile = new Tile(page, x, y);
                Rectangle bounds = new Rectangle(x, y, tile.width, tile.height);
                tile.after = InkMove.render(page, bounds, source, destination, dx, dy);
                if (!Objects.deepEquals(tile.samples(tile.before), tile.samples(tile.after))) {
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
        Map<Long, Tile> resident = tiles;
        if (resident == null) {
            return 0;
        }
        return bytes + 1536L * resident.size();
    }

    void spill(Executor worker) {
        spilling = true;
        worker.execute(() -> {
            try {
                if (!discarded) {
                    InkArchive written = InkArchive.write(tiles.values());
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
        Map<Long, Tile> resident = tiles;
        if (resident == null) {
            return false;
        }
        applyTiles(page, forward, resident);
        return true;
    }

    private static void applyTiles(BufferedImage page, boolean forward, Map<Long, Tile> resident) {
        for (Tile tile : resident.values()) {
            applyTile(page, tile.x, tile.y, forward ? tile.after : tile.before);
        }
    }

    Consumer<BufferedImage> prepareReplay(BufferedImage page, boolean forward) throws IOException {
        Map<Long, Tile> resident = tiles;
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

    static final class Tile {
        final int x;
        final int y;
        final int width;
        final int height;
        final BufferedImage before;
        BufferedImage after;

        Tile(BufferedImage page, int x, int y) {
            this.x = x;
            this.y = y;
            width = Math.min(TILE, page.getWidth() - x);
            height = Math.min(TILE, page.getHeight() - y);
            before = copy(page);
        }

        BufferedImage copy(BufferedImage page) {
            WritableRaster raster = page.getColorModel().createCompatibleWritableRaster(width, height);
            raster.setRect(page.getRaster().createChild(x, y, width, height, 0, 0, null));
            return new BufferedImage(page.getColorModel(), raster, page.isAlphaPremultiplied(), null);
        }

        Object samples(BufferedImage image) {
            return image.getRaster().getDataElements(0, 0, width, height, null);
        }

        long bytes() {
            return pixelBytes(before) + pixelBytes(after);
        }

        private long pixelBytes(BufferedImage image) {
            DataBuffer data = image.getRaster().getDataBuffer();
            return (long) data.getSize() * data.getNumBanks() * DataBuffer.getDataTypeSize(data.getDataType()) / 8;
        }
    }
}
