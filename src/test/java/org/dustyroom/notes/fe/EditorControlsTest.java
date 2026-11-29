package org.dustyroom.notes.fe;

import com.formdev.flatlaf.FlatPropertiesLaf;
import java.awt.*;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.awt.image.BufferedImage;
import javax.swing.*;
import org.dustyroom.notes.be.models.DrawingTool;
import org.dustyroom.notes.be.models.Paper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EditorControlsTest {
    @Test
    void paperMenuAndToolbarFollowTheActiveSheet() throws Exception {
        JRootPane root = new JRootPane();
        SwingUtilities.invokeAndWait(() -> NotebookWindow.installEditor(root));
        PaperPicker picker = EditorComponents.find(root, PaperPicker.class);
        PageCanvas page = EditorComponents.find(root, PageCanvas.class);
        NotebookFiles files = (NotebookFiles) root.getJMenuBar().getMenu(0);
        JMenu paperMenu = (JMenu) InkColorControlsTest.button(root.getJMenuBar(), "Paper");
        JPopupMenu choices = picker.getComponentPopupMenu();
        clickAndWait(page, (JMenuItem) choices.getComponent(1));
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(4, choices.getComponentCount());
            assertEquals(Paper.DOTS, page.notebook().paper(0));
            assertTrue(InkColorControlsTest.button(paperMenu, "Dots").isSelected());
        });
        clickAndWait(page, InkColorControlsTest.button(paperMenu, "Grid"));
        clickAndWait(page, root.getJMenuBar().getMenu(1).getItem(0));
        SwingUtilities.invokeAndWait(() -> assertEquals("Dots ▾", picker.getText()));
        clickAndWait(page, root.getJMenuBar().getMenu(1).getItem(1));
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(((JMenuItem) choices.getComponent(3)).isSelected());
            JLabel label = EditorComponents.find(picker.getParent(), JLabel.class);
            assertSame(picker, label.getLabelFor());
            assertEquals("Background preset", label.getText());
            PenToolbar toolbar = EditorComponents.find(root, PenToolbar.class);
            assertEquals(EditorComponents.find(toolbar, JButton.class).getPreferredSize().height,
                    picker.getPreferredSize().height);
            assertEquals("Grid ▾", picker.getText());
            assertTrue(picker.getAccessibleContext().getAccessibleName().contains("Grid"));
            files.setEnabled(false);
            assertFalse(picker.isEnabled());
        });
    }

    private void clickAndWait(PageCanvas page, AbstractButton button) throws Exception {
        CountDownLatch changed = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            page.addPropertyChangeListener("page", event -> changed.countDown());
            button.doClick();
        });
        assertTrue(changed.await(5, TimeUnit.SECONDS));
    }

    @Test
    void selectedFrameAndArmedGlyphUseSeparatePaintStates() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            LookAndFeel original = UIManager.getLookAndFeel();
            try {
                for (String theme : List.of("ayu-light", "ayu-dark")) {
                    Properties palette = new Properties();
                    try (InputStream input = Appearance.class.getResourceAsStream(theme + ".properties")) {
                        palette.load(input);
                    }
                    UIManager.setLookAndFeel(new FlatPropertiesLaf(theme, palette));
                    for (DrawingTool tool : DrawingTool.values()) {
                        checkRow(tool);
                    }
                }
            } catch (IOException | UnsupportedLookAndFeelException failure) {
                throw new AssertionError(failure);
            } finally {
                try {
                    UIManager.setLookAndFeel(original);
                } catch (UnsupportedLookAndFeelException failure) {
                    throw new AssertionError(failure);
                }
            }
        });
    }

    private static void checkRow(DrawingTool tool) {
        ToolChoice row = new ToolChoice(tool);
        row.setSize(60, 44);
        row.setSelected(true);
        BufferedImage selected = render(row);
        int accent = UIManager.getColor("List.selectionBackground").getRGB();
        assertEquals(accent, selected.getRGB(20, 3));
        row.setSelected(false);
        row.setArmed(true);
        BufferedImage armed = render(row);
        assertEquals(accent, armed.getRGB(10, 10));
        int foreground = UIManager.getColor("List.selectionForeground").getRGB();
        Rectangle ink = new Rectangle();
        boolean found = false;
        for (int y = 6; y < 38; y++) {
            for (int x = 6; x < 54; x++) {
                if (armed.getRGB(x, y) == foreground) {
                    if (!found) {
                        ink.setLocation(x, y);
                        found = true;
                    }
                    ink.add(x, y);
                }
            }
        }
        assertTrue(found, tool.name());
        assertEquals(30, ink.getCenterX(), 2);
        assertEquals(22, ink.getCenterY(), 2);
    }

    private static BufferedImage render(JComponent component) {
        BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            component.paint(graphics);
        } finally {
            graphics.dispose();
        }
        return image;
    }
}
