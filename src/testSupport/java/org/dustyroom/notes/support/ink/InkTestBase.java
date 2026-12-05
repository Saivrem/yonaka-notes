package org.dustyroom.notes.support.ink;

import java.awt.Point;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.notebook.NotebookTestBase;
import org.dustyroom.notes.support.scenario.Scenario;

import static org.junit.jupiter.api.Assertions.assertNull;

public abstract class InkTestBase extends NotebookTestBase {
    protected final Scenario<InkSession> createInkNotebook(String specification) {
        return Scenario.start(() -> new InkSession(createNotebook("ink/" + specification), workspace.resolve("color.tif")));
    }

    protected final Scenario<InkSession> openInkNotebook(String fixture) {
        return Scenario.start(() -> {
            Path file = resources.copy("ink/" + fixture, workspace.resolve(fixture));
            return new InkSession(openNotebook(file), file);
        });
    }

    protected final Scenario.Step<InkSession> stroke(String fixture) {
        return session -> resources.json("ink/strokes/" + fixture, PenStroke.class).stroke(session.notebook);
    }

    protected final Scenario.Step<InkSession> gesture(String fixture) {
        return session -> {
            PenStroke stroke = resources.json("ink/strokes/" + fixture, PenStroke.class);
            session.notebook.beginGesture();
            try {
                stroke.stroke(session.notebook);
            } finally {
                session.notebook.finishGesture();
            }
        };
    }

    private record Dot(int x, int y, int width) {
        void draw(Notebook notebook) {
            Point point = new Point(x, y);
            notebook.draw(point, point, width);
        }
    }

    protected final Scenario.Step<InkSession> drawDot(String fixture) {
        return session -> resources.json("ink/strokes/" + fixture, Dot.class).draw(session.notebook);
    }

    protected final Scenario.Step<InkSession> inkMatches(String state) {
        return session -> expected(state).assertMatches(session.notebook.page(), state);
    }

    protected final Scenario.Step<InkSession> compositeMatches(String state) {
        return session -> expected(state).assertMatches(ImageIO.read(session.file.toFile()), state);
    }

    private InkPixels expected(String state) throws IOException {
        return resources.json("ink/expected/" + state + ".json", InkPixels.class);
    }

    protected final Scenario.Step<InkSession> pageEvicted(int index) {
        return session -> assertNull(session.notebook.cachedPage(index));
    }

    protected final Scenario.Step<InkSession> selectPage(int index) {
        return session -> session.notebook.select(index);
    }

    @AllArgsConstructor(access = AccessLevel.PRIVATE)
    protected final class InkSession {
        private Notebook notebook;
        private final Path file;

        public void undo() throws IOException {
            notebook.undo();
        }

        public void redo() throws IOException {
            notebook.redo();
        }

        public void append() throws IOException {
            notebook.append();
        }

        public void saveAs() throws IOException {
            NotebookDocuments.save(notebook, file, true);
        }

        public void save() throws IOException {
            NotebookDocuments.save(notebook, file, false);
        }

        public void close() {
            if (notebook != null) {
                closeNotebook(notebook);
                notebook = null;
            }
        }

        public void reopen() throws IOException {
            close();
            notebook = openNotebook(file);
        }
    }
}
