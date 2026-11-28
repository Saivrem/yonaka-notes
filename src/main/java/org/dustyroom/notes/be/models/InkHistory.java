package org.dustyroom.notes.be.models;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import org.dustyroom.notes.be.services.InkMove;
import java.awt.image.DataBuffer;
import java.awt.image.WritableRaster;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.dustyroom.notes.be.utils.RasterImages;

/** A page's revisions survive raster cache eviction. Only touched tiles are retained. */
final class InkHistory {
    private static final int TILE = 32;
    final ArrayDeque<Edit> undo = new ArrayDeque<>();
    final ArrayDeque<Edit> redo = new ArrayDeque<>();
    long revision;
    long saved;
    long bytes;

    static final class Edit {
        final long before;
        final long after;
        final Map<Long, Tile> tiles = new HashMap<>();
        long bytes;
        private long lastKey = -1;
        private boolean oversized;

        Edit(long before, long after) {
            this.before = before;
            this.after = after;
        }

        void capture(BufferedImage page, int x, int y) {
            int left = x / TILE * TILE;
            int top = y / TILE * TILE;
            long key = (long) top * page.getWidth() + left;
            if (oversized || key == lastKey) {
                return;
            }
            lastKey = key;
            if (!tiles.containsKey(key)) {
                Tile tile = new Tile(page, left, top);
                bytes += tile.bytes() * 2;
                if (bytes > Notebook.HISTORY_LIMIT) {
                    tiles.clear();
                    oversized = true;
                } else {
                    tiles.put(key, tile);
                }
            }
        }

        boolean finish(BufferedImage page) {
            if (oversized) {
                return true;
            }
            tiles.values().removeIf(tile -> {
                tile.after = tile.copy(page);
                if (Objects.deepEquals(tile.samples(tile.before), tile.samples(tile.after))) {
                    bytes -= tile.bytes() * 2;
                    return true;
                }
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
                    bytes += tile.bytes() * 2;
                    if (bytes > Notebook.HISTORY_LIMIT) {
                        throw new IllegalStateException("This page has too much ink to clear with Undo.");
                    }
                    WritableRaster blank = page.getColorModel().createCompatibleWritableRaster(width, height);
                    tile.after = new BufferedImage(page.getColorModel(), blank, page.isAlphaPremultiplied(), null);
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
                        bytes += tile.bytes() * 2;
                    }
                }
            }
        }

        void apply(BufferedImage page, boolean forward) {
            for (Tile tile : tiles.values()) {
                tile.apply(page, forward);
            }
        }
    }

    private static final class Tile {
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
            DataBuffer data = before.getRaster().getDataBuffer();
            return (long) data.getSize() * data.getNumBanks() * DataBuffer.getDataTypeSize(data.getDataType()) / 8;
        }

        void apply(BufferedImage page, boolean forward) {
            BufferedImage source = forward ? after : before;
            if (RasterImages.isGray(source) && !RasterImages.isGray(page)) {
                source = RasterImages.colorizeGray(source);
            } else if (!source.getColorModel().hasAlpha() && page.getColorModel().hasAlpha()) {
                source = RasterImages.withAlpha(source);
            }
            page.getRaster().setRect(x, y, source.getRaster());
        }
    }

    void commit(Edit edit) {
        for (Edit discarded : redo) {
            bytes -= discarded.bytes;
        }
        redo.clear();
        revision = edit.after;
        if (edit.oversized) {
            undo.clear();
            bytes = 0;
        } else {
            undo.addLast(edit);
            bytes += edit.bytes;
        }
    }

    void trim() {
        Edit discarded = undo.isEmpty() ? redo.removeFirst() : undo.removeFirst();
        bytes -= discarded.bytes;
    }
}
