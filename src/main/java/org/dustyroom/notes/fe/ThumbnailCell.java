package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.ListCellRenderer;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

final class ThumbnailCell extends JLabel implements ListCellRenderer<Integer> {
    private final Map<Integer, PageThumbnail> previews;
    private final TrashIcon trash = new TrashIcon();
    private Color trashColor;

    ThumbnailCell(Map<Integer, PageThumbnail> previews) {
        super("", SwingConstants.CENTER);
        this.previews = previews;
        setHorizontalTextPosition(SwingConstants.CENTER);
        setVerticalTextPosition(SwingConstants.BOTTOM);
    }

    @Override
    public Component getListCellRendererComponent(JList<? extends Integer> list, Integer number, int index,
                                                 boolean selected, boolean focus) {
        setText(number.toString());
        setIcon(previews.get(index));
        setForeground(list.getForeground());
        setBorder(selected ? BorderFactory.createLineBorder(list.getSelectionBackground(), 2) : null);
        trashColor = list.isEnabled() && list.getModel().getSize() > 1
                ? list.getForeground() : UIManager.getColor("Label.disabledForeground");
        return this;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Rectangle button = ThumbnailList.trashBounds(new Rectangle(0, 0, getWidth(), getHeight()));
        trash.paint(graphics, button.x, button.y, trashColor);
    }
}
