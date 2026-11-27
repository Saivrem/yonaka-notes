package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.image.BufferedImage;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NotebookWindowTest {
    @Test
    void newNotebookMenuReplacesTheDisplayedPage() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            NotebookWindow.installEditor(root);
            JScrollPane scroll = (JScrollPane) root.getContentPane().getComponent(0);
            JLabel page = (JLabel) scroll.getViewport().getView();
            BufferedImage first = displayedImage(page);
            first.setRGB(0, 0, Color.BLACK.getRGB());

            JMenu file = root.getJMenuBar().getMenu(0);
            JMenuItem newNotebook = file.getItem(0);
            assertEquals("File", file.getText());
            assertEquals("New Notebook", newNotebook.getText());
            newNotebook.doClick();

            BufferedImage second = displayedImage(page);
            assertNotSame(first, second);
            assertEquals(Color.WHITE.getRGB(), second.getRGB(0, 0));
            assertEquals(Color.BLACK.getRGB(), first.getRGB(0, 0));
        });
    }

    private static BufferedImage displayedImage(JLabel page) {
        ImageIcon icon = (ImageIcon) page.getIcon();
        return (BufferedImage) icon.getImage();
    }
}
