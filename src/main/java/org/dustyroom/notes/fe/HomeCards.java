package org.dustyroom.notes.fe;

import java.awt.*;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.*;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.persistence.RecentNotebook;
import org.dustyroom.notes.fe.i18n.UiText;

/** Full-width rows and fixed-size tiles share the same keyboard-accessible actions. */
final class HomeCards extends JPanel implements Scrollable {
    private static final int WIDTH = 190;
    private static final int GAP = 10;
    private final Map<String, JButton> detailButtons = new HashMap<>();
    private final Map<String, JButton> openButtons = new HashMap<>();
    private final Map<String, JButton> removeButtons = new HashMap<>();
    private boolean detailsFocused;
    private boolean tiles;
    private boolean editable = true;
    private Set<String> pending = Set.of();

    void display(List<RecentNotebook> entries, Set<String> pending, boolean grid,
                 Consumer<RecentNotebook> open, Consumer<RecentNotebook> details,
                 Consumer<RecentNotebook> hide, Consumer<RecentNotebook> delete) {
        tiles = grid;
        this.pending = pending;
        removeAll();
        detailButtons.clear();
        openButtons.clear();
        removeButtons.clear();
        for (RecentNotebook entry : entries) {
            String path = entry.getPath().toString();
            boolean saving = pending.contains(path);
            JPanel card = new JPanel(new BorderLayout(8, 4));
            card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEtchedBorder(),
                    BorderFactory.createEmptyBorder(8, 8, 8, 8)));
            String name = entry.getTitle();
            String summary = entry.getDetails() == null ? "" : entry.getDetails().getInfo().getDescription();
            JButton body = new JButton();
            body.setLayout(new BorderLayout(12, 4));
            body.setContentAreaFilled(false);
            body.setBorderPainted(false);
            body.setMargin(new Insets(0, 0, 0, 0));
            body.getAccessibleContext().setAccessibleName(name);
            JLabel cover = new JLabel(new CoverIcon(entry.getCover(), grid ? 126 : 64, grid ? 164 : 80));
            body.add(cover, grid ? BorderLayout.NORTH : BorderLayout.WEST);
            JLabel caption = new JLabel();
            caption.setFont(caption.getFont().deriveFont(Font.BOLD));
            String escaped = escape(name);
            if (grid) {
                caption.setHorizontalAlignment(SwingConstants.CENTER);
                caption.setText("<html><div style='text-align:center;width:116px'>" + escaped + "</div></html>");
                if (!summary.isBlank()) {
                    HomeCardHover.install(body, cover, summary);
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
            if (saving) {
                JLabel state = UiText.label("home.savePending");
                if (grid) {
                    state.setHorizontalAlignment(SwingConstants.CENTER);
                }
                copy.add(state, BorderLayout.SOUTH);
                UiText.bind(body, "accessible", target -> target.getAccessibleContext()
                        .setAccessibleDescription(I18n.text("home.savePending")));
            }
            body.add(copy);
            bind(body, true, () -> {
                detailsFocused = false;
                open.accept(entry);
            });
            JButton info = new JButton();
            UiText.bind(info, "text", target -> target.setText(grid ? "ⓘ " + I18n.text("home.details") : "ⓘ"));
            UiText.bind(info, "accessible", target -> target.getAccessibleContext().setAccessibleName(
                    I18n.text("home.details") + " · " + name));
            UiText.tooltip(info, "home.details");
            bind(info, false, () -> {
                detailsFocused = true;
                details.accept(entry);
            });
            openButtons.put(path, body);
            detailButtons.put(path, info);
            JButton remove = new JButton(new TrashIcon());
            remove.setMargin(new Insets(0, 3, 0, 3));
            UiText.tooltip(remove, "home.remove");
            UiText.bind(remove, "accessible", target -> target.getAccessibleContext().setAccessibleName(
                    I18n.text("home.remove") + " · " + name));
            JPopupMenu menu = new JPopupMenu();
            menu.add(UiText.item("home.hide")).addActionListener(event -> hide.accept(entry));
            menu.add(UiText.item("home.delete")).addActionListener(event -> delete.accept(entry));
            remove.setComponentPopupMenu(menu);
            bind(remove, false, () -> {
                menu.show(remove, 0, remove.getHeight());
                MenuSelectionManager.defaultManager().setSelectedPath(new MenuElement[]{menu, menu.getSubElements()[0]});
            });
            removeButtons.put(path, remove);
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
        updateButtons();
        revalidate();
        repaint();
    }

    void restoreFocus(Path path) {
        JButton button = (detailsFocused ? detailButtons : openButtons).get(path.toString());
        if (button != null) {
            button.requestFocusInWindow();
        }
    }

    @Override public void setEnabled(boolean enabled) {
        if (isEnabled() == enabled) {
            return;
        }
        super.setEnabled(enabled);
        updateButtons();
    }

    void setEditable(boolean editable) {
        if (this.editable != editable) {
            this.editable = editable;
            updateButtons();
        }
    }

    private void updateButtons() {
        boolean canEdit = isEnabled() && editable;
        openButtons.values().forEach(button -> button.setEnabled(isEnabled()));
        detailButtons.forEach((path, button) -> button.setEnabled(canEdit && !pending.contains(path)));
        removeButtons.forEach((path, button) -> button.setEnabled(canEdit && !pending.contains(path)));
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }

    private void bind(JButton button, boolean paintFocusBorder, Runnable action) {
        button.addActionListener(event -> action.run());
        button.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "activate");
        button.getActionMap().put("activate", new EditorAction(null, () -> button.doClick(0)));
        button.addFocusListener(new HomeCardFocus(this, button, paintFocusBorder));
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
