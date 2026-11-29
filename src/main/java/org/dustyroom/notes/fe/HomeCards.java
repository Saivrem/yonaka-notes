package org.dustyroom.notes.fe;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.HierarchyBoundsAdapter;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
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

/** Full-width rows and fixed-size tiles share the same keyboard-accessible actions. */
final class HomeCards extends JPanel implements Scrollable {
    private static final int WIDTH = 190;
    private static final int GAP = 10;
    private final Map<Path, JButton> detailButtons = new HashMap<>();
    private final Map<Path, JButton> openButtons = new HashMap<>();
    private final Map<Path, JButton> removeButtons = new HashMap<>();
    private boolean detailsFocused;
    private boolean tiles;

    void display(List<Entry> entries, boolean grid, Consumer<Entry> open, Consumer<Entry> details,
                 Consumer<Entry> hide, Consumer<Entry> delete) {
        tiles = grid;
        removeAll();
        detailButtons.clear();
        openButtons.clear();
        removeButtons.clear();
        for (Entry entry : entries) {
            JPanel card = new JPanel(new BorderLayout(8, 4));
            card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEtchedBorder(),
                    BorderFactory.createEmptyBorder(8, 8, 8, 8)));
            String name = entry.title();
            String summary = entry.details() == null ? "" : entry.details().info().description();
            JButton body = new JButton();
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
                    attachDescription(body, cover, summary);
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
            JButton remove = new JButton(new TrashIcon());
            remove.setMargin(new Insets(0, 3, 0, 3));
            UiText.tooltip(remove, "home.remove");
            UiText.bind(remove, "accessible", target -> target.getAccessibleContext().setAccessibleName(
                    I18n.text("home.remove") + " · " + name));
            JPopupMenu menu = new JPopupMenu();
            menu.add(UiText.item("home.hide")).addActionListener(event -> hide.accept(entry));
            menu.add(UiText.item("home.delete")).addActionListener(event -> delete.accept(entry));
            remove.setComponentPopupMenu(menu);
            bind(remove, () -> {
                menu.show(remove, 0, remove.getHeight());
                MenuSelectionManager.defaultManager().setSelectedPath(new MenuElement[]{menu, menu.getSubElements()[0]});
            });
            remove.setEnabled(isEnabled());
            removeButtons.put(entry.path(), remove);
            JPanel actions = new JPanel(new BorderLayout(4, 0));
            actions.add(info);
            actions.add(remove, BorderLayout.LINE_END);
            card.add(body);
            if (grid) {
                card.add(actions, BorderLayout.SOUTH);
            } else {
                JPanel corner = new JPanel(new BorderLayout());
                corner.add(actions, BorderLayout.NORTH);
                card.add(corner, BorderLayout.EAST);
            }
            add(card);
        }
        revalidate();
        repaint();
    }

    private static void attachDescription(JButton button, JLabel cover, String summary) {
        button.getAccessibleContext().setAccessibleDescription(summary);
        JTextArea note = new JTextArea(summary) {
            @Override public boolean contains(int x, int y) {
                return false;
            }
        };
        note.setEditable(false);
        note.setFocusable(false);
        note.setLineWrap(true);
        note.setWrapStyleWord(true);
        note.setBackground(UIManager.getColor("ToolTip.background"));
        note.setForeground(UIManager.getColor("ToolTip.foreground"));
        note.setFont(UIManager.getFont("ToolTip.font"));
        note.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEtchedBorder(),
                BorderFactory.createEmptyBorder(5, 7, 5, 7)));
        cover.setLayout(null);
        cover.add(note);
        note.setVisible(false);

        Timer delay = new Timer(1000, event -> {
            int width = cover.getWidth() - 8;
            if (width <= 0 || !button.isEnabled() || button.getModel().isPressed()) {
                return;
            }
            note.setSize(width, Short.MAX_VALUE);
            int height = Math.min(note.getPreferredSize().height, cover.getHeight() - 8);
            if (height > 0) {
                note.setBounds(4, cover.getHeight() - height - 4, width, height);
                note.setVisible(true);
            }
        });
        delay.setRepeats(false);
        Runnable dismiss = () -> {
            delay.stop();
            note.setVisible(false);
        };
        MouseAdapter hover = new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent event) {
                dismiss.run();
                if (button.isEnabled()) {
                    delay.restart();
                }
            }

            @Override public void mouseEntered(MouseEvent event) { mouseMoved(event); }
            @Override public void mouseExited(MouseEvent event) { dismiss.run(); }
            @Override public void mousePressed(MouseEvent event) { dismiss.run(); }
            @Override public void mouseDragged(MouseEvent event) { dismiss.run(); }
        };
        button.addMouseListener(hover);
        button.addMouseMotionListener(hover);
        button.addPropertyChangeListener("enabled", event -> dismiss.run());
        button.addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && !button.isShowing()) {
                dismiss.run();
            }
        });
        button.addHierarchyBoundsListener(new HierarchyBoundsAdapter() {
            @Override public void ancestorMoved(HierarchyEvent event) { dismiss.run(); }
            @Override public void ancestorResized(HierarchyEvent event) { dismiss.run(); }
        });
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
        removeButtons.values().forEach(button -> button.setEnabled(enabled));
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
