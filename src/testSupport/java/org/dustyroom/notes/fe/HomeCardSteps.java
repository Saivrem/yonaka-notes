package org.dustyroom.notes.fe;

import java.awt.Point;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.swing.AbstractButton;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import org.dustyroom.notes.be.io.TiffDetails;
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.persistence.RecentNotebook;
import org.dustyroom.notes.support.editor.EditorComponents;
import org.dustyroom.notes.support.editor.Edt;

import static org.dustyroom.notes.support.FixtureFiles.ROOT;
import static org.dustyroom.notes.support.editor.EditorComponents.button;
import static org.dustyroom.notes.support.editor.EditorComponents.layout;
import static org.junit.jupiter.api.Assertions.*;

final class HomeCardSteps {
    private final Map<String, String> text;
    private HomeCards cards;
    private RecentNotebook first;
    private RecentNotebook second;
    private AbstractButton cover;
    private JTextArea note;
    private RecentNotebook inspected;
    private RecentNotebook opened;
    private RecentNotebook hidden;
    private RecentNotebook deleted;

    HomeCardSteps() {
        try {
            text = ROOT.jsonMap("editor/home/cards.json", String.class);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private RecentNotebook entry(UUID id, String name) {
        String title = text.get(name);
        NotebookInfo info = new NotebookInfo(id, title, text.get("description"));
        return new RecentNotebook(Path.of(title + ".tif"), id, null, new TiffDetails(info, 2), null);
    }

    void showCards(String left, String right, boolean grid, boolean sameId) throws Exception {
        Edt.run(() -> {
            cards = new HomeCards();
            first = entry(UUID.randomUUID(), left);
            second = entry(sameId ? first.getId() : UUID.randomUUID(), right);
            cards.display(List.of(first, second), Set.of(), grid, card -> opened = card, card -> inspected = card,
                    card -> hidden = card, card -> deleted = card);
            cards.setSize(450, 300);
            layout(cards);
        });
    }

    void assertAlignedDetails() throws Exception {
        Edt.run(() -> {
            AbstractButton left = button(cards, "Details · " + first.getTitle());
            AbstractButton right = button(cards, "Details · " + second.getTitle());
            Point leftEdge = SwingUtilities.convertPoint(left, 0, left.getHeight(), cards);
            Point rightEdge = SwingUtilities.convertPoint(right, 0, right.getHeight(), cards);
            assertTrue(leftEdge.x < rightEdge.x);
            assertEquals(leftEdge.y, rightEdge.y);
        });
    }

    void inspectSecondAndOpenFirst() throws Exception {
        Edt.run(() -> {
            button(cards, "Details · " + second.getTitle()).doClick(0);
            assertEquals(second, inspected);
            assertNull(opened);
            button(cards, first.getTitle()).doClick(0);
            assertEquals(first, opened);
        });
    }

    void assertRemovalChoices() throws Exception {
        Edt.run(() -> {
            AbstractButton button = button(cards, "Remove notebook · " + second.getTitle());
            JPopupMenu menu = button.getComponentPopupMenu();
            JMenuItem hide = (JMenuItem) menu.getComponent(0);
            JMenuItem delete = (JMenuItem) menu.getComponent(1);
            assertEquals("Remove from Home", hide.getText());
            assertEquals("Delete from disk…", delete.getText());
            hide.doClick(0);
            assertEquals(second, hidden);
            assertNull(deleted);
            delete.doClick(0);
            assertEquals(second, deleted);
            cards.setEnabled(false);
            assertFalse(button.isEnabled());
        });
    }

    void showHoverCard() throws Exception {
        Edt.run(() -> {
            cards = new HomeCards();
            RecentNotebook entry = entry(UUID.randomUUID(), "hover");
            cards.display(List.of(entry), Set.of(), true, ignored -> {}, ignored -> {}, ignored -> {}, ignored -> {});
            cards.setSize(150, 300);
            layout(cards);
            cover = button(cards, entry.getTitle());
            note = EditorComponents.find(cover, JTextArea.class);
        });
    }

    void movePointer(int event) throws Exception {
        Edt.run(() -> {
            hover(cover, event);
            assertFalse(note.isVisible());
        });
    }

    void awaitDescription() throws Exception {
        FileSession.until("Description on hover", note::isVisible);
        Edt.run(() -> {
            assertEquals(text.get("description"), note.getText());
            assertTrue(cover.contains(SwingUtilities.convertPoint(note, 0, 0, cover)));
            assertTrue(cover.contains(SwingUtilities.convertPoint(note, note.getWidth()-1, note.getHeight()-1, cover)));
        });
    }

    private static void hover(AbstractButton button, int id) {
        button.dispatchEvent(new MouseEvent(button, id, System.currentTimeMillis(), 0, 20, 20, 0, false));
    }
}
