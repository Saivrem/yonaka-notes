package org.dustyroom.notes.fe;

import java.awt.*;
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
    private final JList<Integer> pages = new JList<>();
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
        pages.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        pages.setFixedCellHeight(112);
        pages.setFixedCellWidth(110);
        pages.getAccessibleContext().setAccessibleName("Notebook pages");
        pages.setCellRenderer((list, number, index, selected, focus) -> {
            JLabel cell = new JLabel(number.toString(), previews.get(index), SwingConstants.CENTER);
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
        JScrollPane strip = new JScrollPane(pages);
        strip.setPreferredSize(new Dimension(136, 220));
        strip.getViewport().addChangeListener(event -> loadVisible());
        add(strip);
        append.setToolTipText("Append a blank page");
        append.getAccessibleContext().setAccessibleName("Append a blank page");
        append.setBorder(BorderFactory.createDashedBorder(UIManager.getColor("Label.foreground")));
        append.addActionListener(event -> files.appendPage());
        JPanel addPage = new JPanel(new BorderLayout());
        addPage.add(append);
        JButton options = new JButton("▾");
        options.setToolTipText("Add page options");
        options.getAccessibleContext().setAccessibleName("Add page options");
        JPopupMenu menu = new JPopupMenu();
        JMenuItem image = new JMenuItem("Новая страница из изображения…");
        image.addActionListener(event -> files.appendImage(NotebookFiles.chooseImage(this)));
        menu.add(image);
        JMenuItem samePaper = new JMenuItem("Новая страница с такой же подложкой");
        samePaper.addActionListener(event -> files.appendPage(true));
        menu.add(samePaper);
        JMenuItem sized = new JMenuItem("Новая страница по размеру…");
        sized.addActionListener(event -> files.appendSizedPage(SheetSizeDialog.choose(this)));
        menu.add(sized);
        options.addActionListener(event -> menu.show(options, 0, -menu.getPreferredSize().height));
        addPage.add(options, BorderLayout.EAST);
        add(addPage, BorderLayout.SOUTH);
        canvas.addPropertyChangeListener("page", event -> refresh());
        canvas.addPropertyChangeListener("notebookPaper", event -> {
            previews.clear();
            generation++;
        });
        canvas.addPropertyChangeListener("ink", event -> updateActivePreview());
        files.addPropertyChangeListener("enabled", event -> {
            pages.setEnabled(files.isEnabled());
            append.setEnabled(files.isEnabled());
            options.setEnabled(files.isEnabled());
            if (files.isEnabled()) {
                SwingUtilities.invokeLater(this::refresh);
            }
        });
        refresh();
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
                pages.setModel(new AbstractListModel<>() {
                    public int getSize() { return count; }
                    public Integer getElementAt(int index) { return index + 1; }
                });
            }
            int index = notebook.currentIndex();
            pages.setSelectedIndex(index);
            pages.ensureIndexIsVisible(index);
            position.setText("Page %d / %d".formatted(index + 1, count));
            updateActivePreview();
        } finally {
            updating = false;
        }
        loadVisible();
    }

    private void updateActivePreview() {
        previews.put(notebook.currentIndex(), icon(notebook.page(), notebook.cachedBackground(notebook.currentIndex()), notebook.paper(notebook.currentIndex()), notebook.density(notebook.currentIndex()), notebook.page().getWidth(), notebook.page().getHeight()));
        pages.repaint();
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
                    previews.put(index, icon(cached, notebook.cachedBackground(index), notebook.paper(index), notebook.density(index), cached.getWidth(), cached.getHeight()));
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
                        previews.put(index, get());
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
