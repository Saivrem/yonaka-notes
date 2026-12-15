package org.dustyroom.notes.fe;

import org.dustyroom.notes.fe.i18n.UiText;
import java.awt.*;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import javax.swing.*;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.PageMove;

final class PageSidebar extends JPanel {
    private final PageCanvas canvas;
    private final ThumbnailList pages;
    private final JButton append = new JButton("+");
    private final JLabel position;
    private final Map<Integer, PageThumbnail> previews = new HashMap<>();
    private Notebook notebook;
    private int generation;
    private boolean refreshPending;
    private boolean updating;
    private boolean painted;
    private ThumbnailLoader loader;
    private Rectangle pendingInk;

    PageSidebar(PageCanvas canvas, NotebookFiles files, JLabel position) {
        super(new BorderLayout());
        this.canvas = canvas;
        this.position = position;
        pages = new ThumbnailList(files);
        pages.setToolTipText("");
        pages.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        pages.setFixedCellHeight(112);
        pages.setFixedCellWidth(110);
        UiText.accessible(pages, "page.pages");
        pages.setCellRenderer(new ThumbnailCell(previews));
        pages.addListSelectionListener(event -> {
            if (!updating && !event.getValueIsAdjusting()) {
                files.selectPage(pages.getSelectedIndex());
            }
        });
        JPanel column = new JPanel(new BorderLayout());
        column.add(pages, BorderLayout.NORTH);
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 3));
        append.setPreferredSize(new Dimension(PageThumbnail.SIZE, 32));
        footer.add(append);
        column.add(footer, BorderLayout.CENTER);
        JScrollPane strip = new JScrollPane(column);
        strip.getVerticalScrollBar().setUnitIncrement(16);
        strip.setPreferredSize(new Dimension(136, 220));
        strip.getViewport().addChangeListener(event -> {
            pages.viewportChanged();
            loadVisible();
        });
        add(strip);
        UiText.tooltip(append, "page.blank");
        UiText.accessible(append, "page.blank");
        append.addActionListener(event -> files.appendPage());
        canvas.addPropertyChangeListener("page", event -> {
            painted = false;
            generation++;
            int index = canvas.getNotebook().currentIndex();
            if (Boolean.TRUE.equals(event.getNewValue()) || previews.get(index) == null) {
                previews.remove(index);
            }
            refresh();
        });
        canvas.addPropertyChangeListener("pagePainted", event -> SwingUtilities.invokeLater(this::afterPaint));
        canvas.addPropertyChangeListener("enabled", event -> {
            if (canvas.isEnabled() && refreshPending) {
                refresh();
            }
        });
        canvas.addPropertyChangeListener("notebookPaper", event -> {
            previews.clear();
            generation++;
        });
        canvas.addPropertyChangeListener("ink", event -> inkChanged(event.getNewValue()));
        files.addPropertyChangeListener("pageMoved", event -> pageMoved((PageMove) event.getNewValue()));
        files.addPropertyChangeListener("quitWaiting", event -> {
            if (Boolean.TRUE.equals(event.getNewValue()) && loader != null) {
                files.release(loader);
                loader = null;
                pendingInk = null;
            }
        });
        files.addPropertyChangeListener("enabled", event -> {
            boolean enabled = files.isEnabled();
            pages.setEnabled(enabled);
            append.setEnabled(enabled);
            if (enabled) {
                SwingUtilities.invokeLater(this::restoreSelection);
            } else {
                // A background command may replace a TIFF, evict a layer or change the page order.
                generation++;
            }
        });
        // An editor prepared while Open is in flight receives the real document in the page event.
        if (canvas.isEnabled()) {
            refresh();
        }
    }

    private void restoreSelection() {
        if (canvas.isEnabled() && notebook != null && pages.getSelectedIndex() != notebook.currentIndex()) {
            refresh();
        } else {
            loadVisible();
        }
    }

    private void refresh() {
        refreshPending = !canvas.isEnabled();
        if (refreshPending) {
            return;
        }
        if (notebook != canvas.getNotebook()) {
            notebook = canvas.getNotebook();
            previews.clear();
            generation++;
        }
        syncSelection(notebook.currentIndex());
    }

    private void pageMoved(PageMove move) {
        // A worker may still be decoding the previous occupant of a row.
        generation++;
        Map<Integer, PageThumbnail> reordered = new HashMap<>();
        previews.forEach((index, preview) -> reordered.put(move.newIndex(index), preview));
        previews.clear();
        previews.putAll(reordered);
        resizeAppendButton();
        syncSelection(move.getTo());
        pages.repaint();
    }

    private void syncSelection(int reveal) {
        updating = true;
        try {
            int count = notebook.pageCount();
            if (pages.getModel().getSize() != count) {
                previews.clear();
                generation++;
                pages.setModel(new PageNumbers(count));
            }
            int index = notebook.currentIndex();
            pages.setSelectedIndex(index);
            pages.ensureIndexIsVisible(reveal);
            UiText.text(position, "page.position", index + 1, count);
        } finally {
            updating = false;
        }
        loadVisible();
    }

    private void afterPaint() {
        if (painted || !canvas.isPagePainted() || notebook == null) {
            return;
        }
        painted = true;
        // The first layout now has a real viewport, including when reopening far down the list.
        pages.ensureIndexIsVisible(pages.getSelectedIndex());
        loadVisible();
    }

    private void inkChanged(Object change) {
        if (notebook == null || notebook != canvas.getNotebook()) {
            return;
        }
        int index = notebook.currentIndex();
        PageThumbnail thumbnail = previews.get(index);
        if (change instanceof Rectangle dirty) {
            if (thumbnail != null) {
                thumbnail.updateInk(notebook.getPage(), dirty);
                pages.repaint();
                return;
            }
            if (loader != null && loader.getGeneration() == generation && loader.getIndex() == index) {
                pendingInk = pendingInk == null ? new Rectangle(dirty) : pendingInk.union(dirty);
                return;
            }
        } else if (loader != null && loader.getIndex() == index) {
            generation++;
        }
        previews.remove(index);
        loadVisible();
    }

    private void setPreview(int index, PageThumbnail preview) {
        previews.put(index, preview);
        if (index == notebook.pageCount() - 1) {
            resizeAppendButton();
        }
    }

    private void resizeAppendButton() {
        PageThumbnail last = previews.get(notebook.pageCount() - 1);
        int width = last == null ? PageThumbnail.SIZE : Math.max(44, last.getIconWidth());
        append.setPreferredSize(new Dimension(width, 32));
    }

    private void loadVisible() {
        if (!painted || loader != null || updating || notebook == null || !canvas.isEnabled() || !pages.isEnabled()) {
            return;
        }
        int active = notebook.currentIndex();
        if (!previews.containsKey(active)) {
            preparePreview(active).execute();
            return;
        }

        int first = pages.getFirstVisibleIndex();
        int last = pages.getLastVisibleIndex();
        for (int index = first; index >= 0 && index <= last; index++) {
            if (!previews.containsKey(index)) {
                preparePreview(index).execute();
                return;
            }
        }
    }

    ThumbnailLoader preparePreview(int index) {
        pendingInk = null;
        loader = new ThumbnailLoader(this, notebook, index, generation);
        return loader;
    }

    void previewLoaded(ThumbnailLoader finished) {
        if (finished != loader) {
            // A failed Quit may already have started a replacement for this preview.
            return;
        }
        int index = finished.getIndex();
        if (finished.getGeneration() == generation && painted && canvas.isEnabled() && pages.isEnabled()) {
            try {
                PageThumbnail thumbnail = finished.get();
                if (pendingInk != null) {
                    thumbnail.updateInk(notebook.getPage(), pendingInk);
                }
                setPreview(index, thumbnail);
            } catch (ExecutionException failure) {
                previews.put(index, null);
            } catch (InterruptedException failure) {
                Thread.currentThread().interrupt();
            }
            pages.repaint();
        }
        loader = null;
        pendingInk = null;
        loadVisible();
    }
}
