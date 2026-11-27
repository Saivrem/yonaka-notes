package org.dustyroom.notes;

import javax.swing.JFrame;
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
        window.setSize(960, 720);
        window.setLocationRelativeTo(null);
        window.setVisible(true);
    }
}
