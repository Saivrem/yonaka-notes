package org.dustyroom.notes.fe;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.*;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.persistence.RecentNotebooks.Entry;
import org.dustyroom.notes.fe.i18n.UiText;

/** Full-width rows and fixed-size tiles share the same two keyboard-accessible actions. */
final class HomeCards extends JPanel implements Scrollable {
    private static final int WIDTH = 190;
    private static final int GAP = 10;
    private final Map<Path, JButton> detailButtons = new HashMap<>();
    private final Map<Path, JButton> openButtons = new HashMap<>();
    private boolean detailsFocused;
    private boolean tiles;

    void display(List<Entry> entries, boolean grid, Consumer<Entry> open, Consumer<Entry> details) {
        tiles = grid;
        removeAll();
        detailButtons.clear();
        openButtons.clear();
        for (Entry entry : entries) {
            JPanel card = new JPanel(new BorderLayout(8, 4));
            card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEtchedBorder(),
                    BorderFactory.createEmptyBorder(8, 8, 8, 8)));
            String name = entry.missing() ? I18n.text("home.missing", entry.title()) : entry.title();
            String summary = entry.details() == null ? "" : entry.details().info().description();
            JButton body = grid ? new CoverButton() : new JButton();
            body.setLayout(new BorderLayout(12, 4));
            body.setContentAreaFilled(false);
            body.setBorderPainted(false);
            body.addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent event) { body.setBorderPainted(true); }
                @Override public void focusLost(FocusEvent event) { body.setBorderPainted(false); }
            });
            body.setMargin(new Insets(0, 0, 0, 0));
            body.getAccessibleContext().setAccessibleName(name);
            JLabel cover = new JLabel(new HomePanel.Cover(entry.cover(), grid ? 126 : 64, grid ? 164 : 80));
            body.add(cover, grid ? BorderLayout.NORTH : BorderLayout.WEST);
            JLabel caption = new JLabel();
            caption.setFont(caption.getFont().deriveFont(Font.BOLD));
            String escaped = escape(name);
            if (grid) {
                caption.setHorizontalAlignment(SwingConstants.CENTER);
                caption.setText("<html><div style='text-align:center;width:116px'>" + escaped + "</div></html>");
                if (!summary.isBlank()) {
                    body.setToolTipText(summary);
                }
            } else {
                caption.setText("<html>" + escaped + "</html>");
            }
            JPanel copy = new JPanel(new BorderLayout());
            copy.setOpaque(false);
            copy.add(caption, grid ? BorderLayout.CENTER : BorderLayout.NORTH);
            if (!grid) {
                JLabel excerpt = new JLabel("<html>" + escape(summary) + "</html>");
                excerpt.setVerticalAlignment(SwingConstants.TOP);
                JPanel lines = new JPanel(new BorderLayout());
                lines.setOpaque(false);
                lines.setPreferredSize(new Dimension(0, 2 * excerpt.getFontMetrics(excerpt.getFont()).getHeight()));
                lines.add(excerpt);
                JPanel summaryArea = new JPanel(new BorderLayout());
                summaryArea.setOpaque(false);
                summaryArea.add(lines, BorderLayout.NORTH);
                copy.add(summaryArea);
            }
            body.add(copy);
            bind(body, () -> {
                detailsFocused = false;
                open.accept(entry);
            });
            JButton info = new JButton();
            UiText.bind(info, "text", target -> target.setText(grid ? "ⓘ " + I18n.text("home.details") : "ⓘ"));
            UiText.bind(info, "accessible", target -> target.getAccessibleContext().setAccessibleName(
                    I18n.text("home.details") + " · " + name));
            UiText.tooltip(info, "home.details");
            bind(info, () -> {
                detailsFocused = true;
                details.accept(entry);
            });
            body.setEnabled(isEnabled());
            info.setEnabled(isEnabled());
            openButtons.put(entry.path(), body);
            detailButtons.put(entry.path(), info);
            card.add(body);
            if (grid) {
                card.add(info, BorderLayout.SOUTH);
            } else {
                JPanel corner = new JPanel(new BorderLayout());
                corner.add(info, BorderLayout.NORTH);
                card.add(corner, BorderLayout.EAST);
            }
            add(card);
        }
        revalidate();
        repaint();
    }

    private static final class CoverButton extends JButton {
        @Override
        public Point getToolTipLocation(MouseEvent event) {
            Container card = getParent();
            JComponent collection = (JComponent) card.getParent();
            Rectangle view = collection.getVisibleRect();
            int width = card.getWidth();
            int x = card.getX() + width;
            int y = Math.max(card.getY(), view.y);
            if (x + width > view.x + view.width) {
                x = card.getX() - width;
                if (x < view.x) {
                    x = card.getX();
                    y = card.getY() + card.getHeight();
                }
            }
            return SwingUtilities.convertPoint(collection, x, y, this);
        }

        @Override
        public JToolTip createToolTip() {
            JToolTip tip = new JToolTip() {
                @Override protected void paintComponent(Graphics graphics) {
                    graphics.setColor(getBackground());
                    graphics.fillRect(0, 0, getWidth(), getHeight());
                }
            };
            tip.putClientProperty("html.disable", true);
            tip.setComponent(this);
            tip.setLayout(new BorderLayout());
            JTextArea text = new JTextArea(getToolTipText());
            text.setEditable(false);
            text.setLineWrap(true);
            text.setWrapStyleWord(true);
            text.setFont(tip.getFont());
            text.setBackground(tip.getBackground());
            text.setForeground(tip.getForeground());
            text.setBorder(BorderFactory.createEmptyBorder(5, 7, 5, 7));
            tip.add(text);
            int width = getParent().getWidth();
            Insets border = tip.getInsets();
            text.setSize(Math.max(1, width - border.left - border.right), Short.MAX_VALUE);
            int height = text.getPreferredSize().height + border.top + border.bottom;
            tip.setPreferredSize(new Dimension(width, Math.min(height, getParent().getHeight())));
            return tip;
        }
    }

    void restoreFocus(Path path) {
        JButton button = (detailsFocused ? detailButtons : openButtons).get(path);
        if (button != null) {
            button.requestFocusInWindow();
        }
    }

    @Override public void setEnabled(boolean enabled) {
        if (isEnabled() == enabled) {
            return;
        }
        super.setEnabled(enabled);
        openButtons.values().forEach(button -> button.setEnabled(enabled));
        detailButtons.values().forEach(button -> button.setEnabled(enabled));
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }

    private void bind(JButton button, Runnable action) {
        button.addActionListener(event -> action.run());
        button.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "activate");
        button.getActionMap().put("activate", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { button.doClick(0); }
        });
        button.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent event) {
                scrollRectToVisible(SwingUtilities.convertRectangle(button.getParent(), button.getBounds(), HomeCards.this));
            }
        });
    }

    private int columns() {
        return tiles ? Math.max(1, (getWidth() + GAP) / (WIDTH + GAP)) : 1;
    }

    private int rowHeight() {
        return tiles ? 282 : 100;
    }

    @Override public void doLayout() {
        int columns = columns();
        int width = tiles ? Math.min(WIDTH, getWidth()) : getWidth();
        for (int i = 0; i < getComponentCount(); i++) {
            getComponent(i).setBounds(i % columns * (width + GAP), i / columns * (rowHeight() + GAP), width, rowHeight());
        }
    }

    @Override public Dimension getPreferredSize() {
        int rows = Math.ceilDiv(getComponentCount(), columns());
        return new Dimension(WIDTH, Math.max(0, rows * (rowHeight() + GAP) - GAP));
    }

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int direction, int sign) { return 24; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int direction, int sign) { return Math.max(24, r.height - 24); }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}
