package org.dustyroom.notes.fe;

import java.awt.Color;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.beans.PropertyChangeListener;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.persistence.BackgroundLibrary;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.editor.Edt;
import org.dustyroom.notes.support.editor.MenuItemAdded;
import org.dustyroom.notes.support.editor.controls.MenuGroup;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
final class ControlSteps {
    private final FileSession editor;
    private PaperPicker picker;
    private JMenu paperMenu;
    private JMenu libraryMenu;
    private JPopupMenu choices;

    void launch() throws Exception {
        editor.launch();
        Edt.run(() -> {
            picker = EditorComponents.find(editor.root, PaperPicker.class);
            paperMenu = (JMenu) EditorComponents.button(editor.root.getJMenuBar(), "Paper");
            choices = picker.getComponentPopupMenu();
        });
    }

    Path templateDestination() {
        Path target = NotebookFiles.withExtension(editor.path("practice"), "png");
        assertEquals(editor.path("practice.png"), target);
        Path tiff = editor.path("notebook.TIFF");
        assertEquals(tiff, NotebookFiles.withExtension(tiff, "tif", "tiff"));
        return target;
    }

    void exportTemplate(Path target) throws Exception {
        CountDownLatch exported = new CountDownLatch(2);
        Edt.run(() -> {
            editor.files.addPropertyChangeListener("enabled", event -> {
                if (editor.files.isEnabled()) {
                    exported.countDown();
                }
            });
            editor.files.exportTemplate(target);
            assertFalse(editor.files.isEnabled());
        });
        assertTrue(exported.await(5, TimeUnit.SECONDS));
    }

    void assertToolbarDimensions() throws Exception {
        Map<String, List<Integer>> expected = ROOT.jsonListMap("editor/controls/dimensions.json", Integer.class);
        Map<String, List<Integer>> actual = Edt.call(() -> {
            Map<String, List<Integer>> sizes = new HashMap<>();
            PenToolbar toolbar = EditorComponents.find(editor.root, PenToolbar.class);
            for (String name : List.of("Undo", "Redo")) {
                AbstractButton button = EditorComponents.button(toolbar, name);
                sizes.put(name, List.of(button.getPreferredSize().width, button.getPreferredSize().height,
                        button.getIcon().getIconWidth(), button.getIcon().getIconHeight()));
            }
            ZoomControl zoom = EditorComponents.find(toolbar, ZoomControl.class);
            sizes.put("Zoom field", List.of(EditorComponents.find(zoom, JTextField.class).getPreferredSize().height));
            Dimension button = EditorComponents.find(zoom, JButton.class).getPreferredSize();
            sizes.put("Zoom button", List.of(button.width, button.height));
            return sizes;
        });
        assertEquals(expected, actual);
    }

    private void select(Supplier<AbstractButton> target) throws Exception {
        CountDownLatch changed = new CountDownLatch(1);
        PropertyChangeListener listener = event -> changed.countDown();
        try {
            Edt.run(() -> {
                editor.page.addPropertyChangeListener("page", listener);
                target.get().doClick();
            });
            assertTrue(changed.await(5, TimeUnit.SECONDS));
        } finally {
            Edt.run(() -> editor.page.removePropertyChangeListener("page", listener));
        }
    }

    void selectDotsFromToolbar() throws Exception {
        select(() -> (JMenuItem) choices.getComponent(1));
    }

    void assertDotsSelection() throws Exception {
        Edt.run(() -> {
            assertNotNull(EditorComponents.button(choices, "Import background…"));
            assertEquals(Paper.DOTS, editor.page.getNotebook().paper(0));
            assertTrue(EditorComponents.button(paperMenu, "Dots").isSelected());
        });
    }

    void selectGridFromMenu() throws Exception {
        select(() -> EditorComponents.button(paperMenu, "Grid"));
    }

    void history(int index) throws Exception {
        select(() -> editor.root.getJMenuBar().getMenu(1).getItem(index));
    }

    void assertPickerLabel(String label) throws Exception {
        assertEquals(label, Edt.call(picker::getText));
    }

    void assertGridAccessibleAndDisable() throws Exception {
        Edt.run(() -> {
            assertTrue(((JMenuItem) choices.getComponent(3)).isSelected());
            JLabel label = EditorComponents.find(picker.getParent(), JLabel.class);
            assertSame(picker, label.getLabelFor());
            assertEquals("Background preset", label.getText());
            PenToolbar toolbar = EditorComponents.find(editor.root, PenToolbar.class);
            assertEquals(EditorComponents.find(toolbar, JButton.class).getPreferredSize().height,
                    picker.getPreferredSize().height);
            assertEquals("Grid ▾", picker.getText());
            assertTrue(picker.getAccessibleContext().getAccessibleName().contains("Grid"));
            editor.disableCommands();
            assertFalse(picker.isEnabled());
        });
    }

    void openLibrary() throws Exception {
        BackgroundLibrary library = new BackgroundLibrary(editor.path("backgrounds"));
        Files.createDirectory(library.getDirectory());
        ROOT.copy("persistence/user/guide.png", library.getDirectory().resolve("漢字.png"));
        library.save(library.entries().getFirst(), "Renamed sheet", "Practice");
        MenuItemAdded loaded = new MenuItemAdded("Renamed sheet");
        Edt.run(() -> {
            picker = new PaperPicker(editor.page, editor.files, library);
            libraryMenu = (JMenu) EditorComponents.button(picker.getComponentPopupMenu(), "My backgrounds");
            assertNotNull(EditorComponents.button(picker.getComponentPopupMenu(), "Manage backgrounds…"));
            JPopupMenu popup = libraryMenu.getPopupMenu();
            popup.addContainerListener(loaded);
            for (PopupMenuListener listener : popup.getPopupMenuListeners()) {
                listener.popupMenuWillBecomeVisible(new PopupMenuEvent(popup));
            }
        });
        assertTrue(loaded.await());
    }

    void chooseLibraryPaper() throws Exception {
        select(() -> libraryMenu.getItem(0));
    }

    void chooseKanaPaper() throws Exception {
        select(() -> {
            JMenu languages = (JMenu) worksheets("toolbar").getItem(0);
            JMenu kana = (JMenu) languages.getItem(0);
            return kana.getItem(0);
        });
    }

    void assertUndoableImage(String label) throws Exception {
        assertPickerLabel(label + " ▾");
        Edt.run(() -> {
            assertEquals(Paper.IMAGE, editor.page.getNotebook().paper(0));
            assertTrue(editor.page.undo.isEnabled());
        });
    }

    private JMenu worksheets(String owner) {
        Container source = owner.equals("toolbar") ? picker.getComponentPopupMenu() : editor.root.getJMenuBar();
        return (JMenu) EditorComponents.button(source, "Worksheets");
    }

    void assertTemplateMenus() throws Exception {
        List<MenuGroup> expected = ROOT.jsonList("editor/controls/templates.json", MenuGroup.class);
        Edt.run(() -> {
            for (String owner : List.of("toolbar", "page")) {
                JMenu menu = worksheets(owner);
                List<MenuGroup> actual = new ArrayList<>();
                for (int i = 0; i < menu.getItemCount(); i++) {
                    JMenu group = assertInstanceOf(JMenu.class, menu.getItem(i));
                    List<String> items = IntStream.range(0, group.getItemCount())
                                                  .mapToObj(index -> group.getItem(index).getText())
                                                  .toList();
                    actual.add(new MenuGroup(group.getText(), items));
                }
                assertEquals(expected, actual, owner);
            }
        });
    }

    void chooseTemplate(String label, String owner) throws Exception {
        select(() -> {
            assertNotNull(EditorComponents.button(worksheets("toolbar"), label));
            assertNotNull(EditorComponents.button(worksheets("page"), label));
            return EditorComponents.button(worksheets(owner), label);
        });
    }

    void assertTemplate(String label) throws Exception {
        Edt.run(() -> {
            assertEquals(label, editor.page.getNotebook().paperName(0));
            BufferedImage original = editor.page.getNotebook().readOriginal(0);
            assertEquals(960, original.getWidth());
            assertEquals(1280, original.getHeight());
            assertEquals(0, original.getRGB(0, 0));
        });
    }

    Path saveMusicWithInk() throws Exception {
        Edt.run(() -> {
            editor.page.setSize(editor.page.getPreferredSize());
            editor.page.beginStroke(new Point(100, 44), 1);
            editor.page.endStroke(new Point(120, 44));
        });
        Path file = editor.path("music.tif");
        NotebookDocuments.save(editor.page.getNotebook(), file, true);
        return file;
    }

    void assertSavedMusic(Path file) throws Exception {
        BufferedImage composite = ImageIO.read(file.toFile());
        assertEquals(Color.BLACK.getRGB(), composite.getRGB(220, 88));
        assertNotEquals(Color.WHITE.getRGB(), composite.getRGB(200, 82));
        try (Notebook reopened = TiffReader.open(file)) {
            assertEquals("Manuscript paper", reopened.paperName(0));
            assertEquals(Color.BLACK.getRGB(), reopened.getPage().getRGB(220, 88));
            assertEquals(0, reopened.readOriginal(0).getRGB(220, 88));
        }
    }
}
