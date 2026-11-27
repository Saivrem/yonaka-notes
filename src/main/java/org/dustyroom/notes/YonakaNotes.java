package org.dustyroom.notes;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

public final class YonakaNotes {
    private YonakaNotes() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(YonakaNotes::openWindow);
    }

    private static void openWindow() {
        JFrame window = new JFrame("Yonaka Notes");
        window.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        JLabel page = new JLabel(createBlankPage(), SwingConstants.CENTER);
        window.add(new JScrollPane(page));

        JMenuItem newNotebook = new JMenuItem("New Notebook");
        newNotebook.addActionListener(event -> page.setIcon(createBlankPage()));
        JMenu file = new JMenu("File");
        file.add(newNotebook);
        JMenuBar menu = new JMenuBar();
        menu.add(file);
        window.setJMenuBar(menu);

        window.setSize(960, 720);
        window.setLocationRelativeTo(null);
        window.setVisible(true);
    }

    private static ImageIcon createBlankPage() {
        BufferedImage image = new BufferedImage(480, 640, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
        } finally {
            graphics.dispose();
        }
        return new ImageIcon(image);
    }
}
