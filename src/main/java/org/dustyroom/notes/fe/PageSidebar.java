package org.dustyroom.notes.fe;

import org.dustyroom.notes.fe.i18n.UiText;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import javax.swing.*;
import org.dustyroom.notes.be.models.Notebook;

final class PageSidebar extends JPanel {
    private final PageCanvas canvas;
    private final JList<Integer> pages;
    private final JButton append = new JButton("+");
    private final JLabel position;
    private final Map<Integer, PageThumbnail> previews = new HashMap<>();
    private Notebook notebook;
    private int generation;
    private boolean refreshPending;
    private boolean updating;
    private boolean loading;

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
        strip.getViewport().addChangeListener(event -> loadVisible());
        add(strip);
        UiText.tooltip(append, "page.blank");
        UiText.accessible(append, "page.blank");
        append.addActionListener(event -> files.appendPage());
        canvas.addPropertyChangeListener("page", event -> refresh());
        canvas.addPropertyChangeListener("enabled", event -> {
            if (canvas.isEnabled() && refreshPending) {
                refresh();
            }
        });
        canvas.addPropertyChangeListener("notebookPaper", event -> {
            previews.clear();
            generation++;
        });
        canvas.addPropertyChangeListener("ink", event -> {
            PageThumbnail thumbnail = previews.get(notebook.currentIndex());
            if (thumbnail != null && event.getNewValue() instanceof Rectangle dirty) {
                thumbnail.updateInk(notebook.getPage(), dirty);
                pages.repaint();
            } else {
                updateActivePreview();
            }
        });
        files.addPropertyChangeListener("enabled", event -> {
            pages.setEnabled(files.isEnabled());
            append.setEnabled(files.isEnabled());
            if (files.isEnabled()) {
                SwingUtilities.invokeLater(this::restoreSelection);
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
        updating = true;
        try {
            if (notebook != canvas.getNotebook()) {
                notebook = canvas.getNotebook();
                previews.clear();
                generation++;
            }
            int count = notebook.pageCount();
            if (pages.getModel().getSize() != count) {
                previews.clear();
                generation++;
                pages.setModel(new PageNumbers(count));
            }
            int index = notebook.currentIndex();
            pages.setSelectedIndex(index);
            pages.ensureIndexIsVisible(index);
            UiText.text(position, "page.position", index + 1, count);
            for (int neighbor : new int[]{index - 1, index + 1}) {
                if (neighbor >= 0 && neighbor < count && !previews.containsKey(neighbor)) {
                    BufferedImage ink = notebook.cachedPage(neighbor);
                    if (ink != null) {
                        cachePreview(neighbor, ink);
                    }
                }
            }
            updateActivePreview();
        } finally {
            updating = false;
        }
        loadVisible();
    }

    private void updateActivePreview() {
        cachePreview(notebook.currentIndex(), notebook.getPage());
        pages.repaint();
    }

    private void cachePreview(int index, BufferedImage ink) {
        setPreview(index, new PageThumbnail(ink, notebook.cachedBackground(index), notebook.paper(index),
                notebook.density(index)));
    }

    private void setPreview(int index, PageThumbnail preview) {
        previews.put(index, preview);
        if (index == notebook.pageCount() - 1) {
            append.setPreferredSize(new Dimension(Math.max(44, preview.getIconWidth()), 32));
        }
    }

    private void loadVisible() {
        if (loading || updating || notebook == null || !canvas.isEnabled()) {
            return;
        }
        int first = pages.getFirstVisibleIndex();
        int last = pages.getLastVisibleIndex();
        for (int index = first; index >= 0 && index <= last; index++) {
            if (!previews.containsKey(index)) {
                BufferedImage cached = notebook.cachedPage(index);
                if (cached != null) {
                    cachePreview(index, cached);
                    pages.repaint();
                    continue;
                }
                loadPreview(index);
                return;
            }
        }
    }

    private void loadPreview(int index) {
        ThumbnailLoader loader = new ThumbnailLoader(this, notebook, index, generation);
        loading = true;
        loader.execute();
    }

    void previewLoaded(ThumbnailLoader loader) {
        int index = loader.getIndex();
        try {
            if (loader.getGeneration() == generation && !previews.containsKey(index)) {
                setPreview(index, loader.get());
            }
        } catch (ExecutionException failure) {
            previews.put(index, null);
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
        } finally {
            loading = false;
            pages.repaint();
            loadVisible();
        }
    }
}
