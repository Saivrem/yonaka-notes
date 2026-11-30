package org.dustyroom.notes.fe;

import com.formdev.flatlaf.FlatPropertiesLaf;
import java.awt.*;
import java.awt.event.ContainerAdapter;
import java.awt.event.ContainerEvent;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.nio.file.Path;
import java.nio.file.Files;
import javax.imageio.ImageIO;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import org.dustyroom.notes.be.persistence.BackgroundLibrary;
import org.junit.jupiter.api.io.TempDir;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.awt.image.BufferedImage;
import javax.swing.*;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.be.models.DrawingTool;
import org.dustyroom.notes.be.models.Paper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EditorControlsTest {
    @Test
    void exportsTemplateAfterCheckingTheDestination(@TempDir Path directory) throws Exception {
        Path target = NotebookFiles.withExtension(directory.resolve("practice"), "png");
        assertEquals(directory.resolve("practice.png"), target);
        Path tiff = directory.resolve("notebook.TIFF");
        assertEquals(tiff, NotebookFiles.withExtension(tiff, "tif", "tiff"));
        CountDownLatch exported = new CountDownLatch(2);
        SwingUtilities.invokeAndWait(() -> {
            NotebookFiles files = NotebookWindow.installEditor(new JRootPane());
            files.addPropertyChangeListener("enabled", event -> {
                if (files.isEnabled()) {
                    exported.countDown();
                }
            });
            files.exportTemplate(target);
            assertFalse(files.isEnabled());
        });
        assertTrue(exported.await(5, TimeUnit.SECONDS));
        assertNotNull(ImageIO.read(target.toFile()));
    }

    @Test
    void historyAndZoomMatchTheToolButtonHeight() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JRootPane root = new JRootPane();
            NotebookWindow.installEditor(root);
            PenToolbar toolbar = EditorComponents.find(root, PenToolbar.class);
            for (String name : List.of("Undo", "Redo")) {
                AbstractButton button = InkColorControlsTest.button(toolbar, name);
                assertEquals(new Dimension(38, 38), button.getPreferredSize());
                assertEquals(24, button.getIcon().getIconWidth());
                assertEquals(24, button.getIcon().getIconHeight());
            }
            ZoomControl zoom = EditorComponents.find(toolbar, ZoomControl.class);
            assertEquals(38, EditorComponents.find(zoom, JTextField.class).getPreferredSize().height);
            assertEquals(new Dimension(34, 38), EditorComponents.find(zoom, JButton.class).getPreferredSize());
        });
    }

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
            assertNotNull(InkColorControlsTest.button(choices, "Import background…"));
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

    @Test
    void libraryChoiceAppliesImageAndShowsItsFilename(@TempDir Path directory) throws Exception {
        BackgroundLibrary library = new BackgroundLibrary(directory.resolve("backgrounds"));
        Files.createDirectory(library.directory());
        Path path = library.directory().resolve("漢字.png");
        ImageIO.write(new BufferedImage(4, 5, BufferedImage.TYPE_INT_RGB), "PNG", path.toFile());
        library.save(library.entries().getFirst(), "Renamed sheet", "Practice");
        JRootPane root = new JRootPane();
        CountDownLatch loaded = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            NotebookFiles files = NotebookWindow.installEditor(root);
            PageCanvas page = EditorComponents.find(root, PageCanvas.class);
            PaperPicker picker = new PaperPicker(page, files, library);
            JMenu user = (JMenu) InkColorControlsTest.button(picker.getComponentPopupMenu(), "My backgrounds");
            assertNotNull(InkColorControlsTest.button(picker.getComponentPopupMenu(), "Manage backgrounds…"));
            JPopupMenu popup = user.getPopupMenu();
            popup.addContainerListener(new ContainerAdapter() {
                @Override
                public void componentAdded(ContainerEvent event) {
                    if (event.getChild() instanceof JMenuItem item && "Renamed sheet".equals(item.getText())) {
                        loaded.countDown();
                    }
                }
            });
            for (PopupMenuListener listener : popup.getPopupMenuListeners()) {
                listener.popupMenuWillBecomeVisible(new PopupMenuEvent(popup));
            }
            root.putClientProperty("libraryMenu", user);
            root.putClientProperty("libraryPicker", picker);
        });
        assertTrue(loaded.await(5, TimeUnit.SECONDS));
        PageCanvas page = EditorComponents.find(root, PageCanvas.class);
        JMenu user = (JMenu) root.getClientProperty("libraryMenu");
        clickAndWait(page, user.getItem(0));
        SwingUtilities.invokeAndWait(() -> {
            PaperPicker picker = (PaperPicker) root.getClientProperty("libraryPicker");
            assertEquals("Renamed sheet ▾", picker.getText());
            assertEquals(Paper.IMAGE, page.notebook().paper(0));
            assertTrue(page.undo.isEnabled());
            page.notebook().close();
        });
    }

    @Test
    void worksheetPickerAppliesKanaAsUndoableImagePaper() throws Exception {
        JRootPane root = new JRootPane();
        SwingUtilities.invokeAndWait(() -> NotebookWindow.installEditor(root));
        PageCanvas page = EditorComponents.find(root, PageCanvas.class);
        PaperPicker picker = EditorComponents.find(root, PaperPicker.class);
        JMenu worksheets = (JMenu) InkColorControlsTest.button(picker.getComponentPopupMenu(), "Worksheets");
        JMenu languages = (JMenu) worksheets.getItem(0);
        JMenu kana = (JMenu) languages.getItem(0);
        clickAndWait(page, kana.getItem(0));
        SwingUtilities.invokeAndWait(() -> {
            assertEquals("あいうえお ▾", picker.getText());
            assertEquals(Paper.IMAGE, page.notebook().paper(0));
            assertTrue(page.undo.isEnabled());
            page.notebook().close();
        });
    }

    @Test
    void paperTemplatesCanBeAppliedFromEitherMenuAndSavedWithInk(@TempDir Path directory) throws Exception {
        JRootPane root = new JRootPane();
        SwingUtilities.invokeAndWait(() -> NotebookWindow.installEditor(root));
        PageCanvas page = EditorComponents.find(root, PageCanvas.class);
        PaperPicker picker = EditorComponents.find(root, PaperPicker.class);
        JMenu toolbar = (JMenu) InkColorControlsTest.button(picker.getComponentPopupMenu(), "Worksheets");
        JMenu pageMenu = (JMenu) InkColorControlsTest.button(root.getJMenuBar(), "Worksheets");
        SwingUtilities.invokeAndWait(() -> {
            for (JMenu worksheets : List.of(toolbar, pageMenu)) {
                assertEquals(3, worksheets.getItemCount());
                assertSubmenu(worksheets, 0, "Languages", "Hiragana", "Katakana", "Kanji");
                assertSubmenu(worksheets, 1, "Music", "Manuscript paper", "Guitar tablature");
                assertSubmenu(worksheets, 2, "Other", "Isometric dots", "Cornell notes");
            }
        });
        List<String> labels = List.of("Cornell notes", "Isometric dots", "Guitar tablature", "Manuscript paper");
        for (String label : labels) {
            assertNotNull(InkColorControlsTest.button(toolbar, label));
            assertNotNull(InkColorControlsTest.button(pageMenu, label));
            JMenu menu = label.equals("Manuscript paper") ? pageMenu : toolbar;
            clickAndWait(page, InkColorControlsTest.button(menu, label));
            assertEquals(label, page.notebook().paperName(0));
            BufferedImage original = page.notebook().readOriginal(0);
            assertEquals(960, original.getWidth());
            assertEquals(1280, original.getHeight());
            assertEquals(0, original.getRGB(0, 0));
        }
        SwingUtilities.invokeAndWait(() -> {
            page.setSize(page.getPreferredSize());
            page.beginStroke(new Point(100, 44), 1);
            page.endStroke(new Point(120, 44));
        });
        Path file = directory.resolve("music.tif");
        try (Notebook notebook = page.notebook()) {
            NotebookDocuments.save(notebook, file, true);
        }
        BufferedImage composite = ImageIO.read(file.toFile());
        assertEquals(Color.BLACK.getRGB(), composite.getRGB(220, 88));
        assertNotEquals(Color.WHITE.getRGB(), composite.getRGB(200, 82));
        try (Notebook reopened = TiffReader.open(file)) {
            assertEquals("Manuscript paper", reopened.paperName(0));
            assertEquals(Color.BLACK.getRGB(), reopened.page().getRGB(220, 88));
            assertEquals(0, reopened.readOriginal(0).getRGB(220, 88));
        }
    }

    private static void assertSubmenu(JMenu parent, int index, String title, String... items) {
        JMenu submenu = assertInstanceOf(JMenu.class, parent.getItem(index));
        assertEquals(title, submenu.getText());
        assertEquals(items.length, submenu.getItemCount());
        for (int i = 0; i < items.length; i++) {
            assertEquals(items[i], submenu.getItem(i).getText());
        }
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
