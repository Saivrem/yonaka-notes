package org.dustyroom.notes.fe;

import org.dustyroom.notes.fe.i18n.UiText;
import java.awt.*;
import java.awt.event.MouseEvent;
import org.dustyroom.notes.be.i18n.I18n;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import javax.swing.*;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.services.PaperRenderer;

final class PageSidebar extends JPanel {
    private static final int SIZE = 84;
    private final PageCanvas canvas;
    private final JList<Integer> pages;
    private final JButton append = new JButton("+");
    private final JLabel position;
    private final Map<Integer, Icon> previews = new HashMap<>();
    private Notebook notebook;
    private int generation;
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
        pages.setCellRenderer((list, number, index, selected, focus) -> {
            JLabel cell = new JLabel(number.toString(), previews.get(index), SwingConstants.CENTER) {
                @Override
                protected void paintComponent(Graphics graphics) {
                    super.paintComponent(graphics);
                    Rectangle button = trashBounds(new Rectangle(0, 0, getWidth(), getHeight()));
                    Graphics2D pen = (Graphics2D) graphics.create();
                    try {
                        pen.translate(button.x, button.y);
                        pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        pen.setColor(list.isEnabled() && list.getModel().getSize() > 1
                                ? list.getForeground() : UIManager.getColor("Label.disabledForeground"));
                        pen.setStroke(new BasicStroke(1.5f));
                        pen.drawRoundRect(7, 8, 10, 12, 2, 2);
                        pen.drawLine(5, 6, 19, 6);
                        pen.drawLine(10, 4, 14, 4);
                        pen.drawLine(10, 11, 10, 17);
                        pen.drawLine(14, 11, 14, 17);
                    } finally {
                        pen.dispose();
                    }
                }
            };
            cell.setHorizontalTextPosition(SwingConstants.CENTER);
            cell.setVerticalTextPosition(SwingConstants.BOTTOM);
            cell.setForeground(list.getForeground());
            if (selected) {
                cell.setBorder(BorderFactory.createLineBorder(list.getSelectionBackground(), 2));
            }
            return cell;
        });
        pages.addListSelectionListener(event -> {
            if (!updating && !event.getValueIsAdjusting()) {
                files.selectPage(pages.getSelectedIndex());
            }
        });
        JPanel column = new JPanel(new BorderLayout());
        column.add(pages, BorderLayout.NORTH);
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 3));
        append.setPreferredSize(new Dimension(SIZE, 32));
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
        canvas.addPropertyChangeListener("notebookPaper", event -> {
            previews.clear();
            generation++;
        });
        canvas.addPropertyChangeListener("ink", event -> updateActivePreview());
        files.addPropertyChangeListener("enabled", event -> {
            pages.setEnabled(files.isEnabled());
            append.setEnabled(files.isEnabled());
            if (files.isEnabled()) {
                SwingUtilities.invokeLater(this::refresh);
            }
        });
        refresh();
    }

    private static Rectangle trashBounds(Rectangle cell) {
        return new Rectangle(cell.x + cell.width - 27, cell.y + cell.height - 26, 24, 24);
    }

    private static final class ThumbnailList extends JList<Integer> {
        private final NotebookFiles files;
        private int pressed = -1;

        ThumbnailList(NotebookFiles files) {
            this.files = files;
        }

        private int trashAt(Point point) {
            int index = locationToIndex(point);
            if (index >= 0 && trashBounds(getCellBounds(index, index)).contains(point)) {
                return index;
            }
            return -1;
        }

        @Override
        public String getToolTipText(MouseEvent event) {
            int index = trashAt(event.getPoint());
            return index < 0 ? null : I18n.text("page.deleteNumber", index + 1);
        }

        @Override
        protected void processMouseEvent(MouseEvent event) {
            if (SwingUtilities.isLeftMouseButton(event)) {
                int index = trashAt(event.getPoint());
                if (event.getID() == MouseEvent.MOUSE_PRESSED) {
                    pressed = index;
                }
                if (event.getID() == MouseEvent.MOUSE_RELEASED && pressed >= 0) {
                    int target = pressed;
                    pressed = -1;
                    if (isEnabled() && target == index) {
                        files.deletePage(target);
                    }
                    return;
                }
                if (index >= 0) {
                    return;
                }
            }
            super.processMouseEvent(event);
        }

        @Override
        protected void processMouseMotionEvent(MouseEvent event) {
            if (pressed < 0) {
                super.processMouseMotionEvent(event);
            }
        }
    }

    private void refresh() {
        if (!canvas.isEnabled()) {
            return;
        }
        updating = true;
        try {
            if (notebook != canvas.notebook()) {
                notebook = canvas.notebook();
                previews.clear();
                generation++;
            }
            int count = notebook.pageCount();
            if (pages.getModel().getSize() != count) {
                previews.clear();
                generation++;
                pages.setModel(new AbstractListModel<>() {
                    public int getSize() { return count; }
                    public Integer getElementAt(int index) { return index + 1; }
                });
            }
            int index = notebook.currentIndex();
            pages.setSelectedIndex(index);
            pages.ensureIndexIsVisible(index);
            UiText.text(position, "page.position", index + 1, count);
            for (int neighbor : new int[]{index - 1, index + 1}) {
                if (neighbor >= 0 && neighbor < count && !previews.containsKey(neighbor)) {
                    BufferedImage ink = notebook.cachedPage(neighbor);
                    if (ink != null) {
                        setPreview(neighbor, icon(ink, notebook.cachedBackground(neighbor), notebook.paper(neighbor),
                                notebook.density(neighbor), ink.getWidth(), ink.getHeight()));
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
        setPreview(notebook.currentIndex(), icon(notebook.page(), notebook.cachedBackground(notebook.currentIndex()), notebook.paper(notebook.currentIndex()), notebook.density(notebook.currentIndex()), notebook.page().getWidth(), notebook.page().getHeight()));
        pages.repaint();
    }

    private void setPreview(int index, Icon preview) {
        previews.put(index, preview);
        if (index == notebook.pageCount() - 1) {
            append.setPreferredSize(new Dimension(Math.max(44, preview.getIconWidth()), 32));
        }
    }

    private static ImageIcon icon(BufferedImage page, BufferedImage background, Paper paper, int density, int pageWidth, int pageHeight) {
        double scale = Math.min((double) SIZE / pageWidth, (double) SIZE / pageHeight);
        int width = Math.max(1, (int) Math.round(pageWidth * scale));
        int height = Math.max(1, (int) Math.round(pageHeight * scale));
        BufferedImage thumb = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = thumb.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.scale((double) width / pageWidth, (double) height / pageHeight);
            PaperRenderer.paint(graphics, page, background, paper, pageWidth, pageHeight, density);
        } finally {
            graphics.dispose();
        }
        return new ImageIcon(thumb) {
            private BufferedImage dark;
            private Color lastPaper;

            @Override
            public void paintIcon(Component component, Graphics graphics, int x, int y) {
                Color paperColor = UIManager.getColor("Notes.darkPaper");
                if (paperColor == null) {
                    super.paintIcon(component, graphics, x, y);
                    return;
                }
                if (!paperColor.equals(lastPaper)) {
                    dark = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
                    dark.setRGB(0, 0, width, height, thumb.getRGB(0, 0, width, height, null, 0, width), 0, width);
                    SheetDisplay.tint(dark, paperColor);
                    lastPaper = paperColor;
                }
                graphics.drawImage(dark, x, y, null);
            }
        };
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
                    setPreview(index, icon(cached, notebook.cachedBackground(index), notebook.paper(index), notebook.density(index), cached.getWidth(), cached.getHeight()));
                    pages.repaint();
                    continue;
                }
                loadPreview(index);
                return;
            }
        }
    }

    private void loadPreview(int index) {
        int requested = generation;
        Notebook.StoredPage source = notebook.storedPage(index);
        Notebook.StoredPage background = notebook.storedBackground(index);
        Paper paper = notebook.paper(index);
        int density = notebook.density(index);
        loading = true;
        new SwingWorker<ImageIcon, Void>() {
            protected ImageIcon doInBackground() throws Exception {
                TiffReader.Preview preview = source.preview(SIZE);
                return icon(preview.image(), background == null ? null : background.read(SIZE), paper, density, preview.width(), preview.height());
            }
            protected void done() {
                try {
                    if (requested == generation && !previews.containsKey(index)) {
                        setPreview(index, get());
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
        }.execute();
    }
}
