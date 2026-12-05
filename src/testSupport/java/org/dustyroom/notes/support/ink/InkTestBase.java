package org.dustyroom.notes.support.ink;

import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.dustyroom.notes.support.notebook.NotebookTestBase;
import org.dustyroom.notes.support.scenario.Scenario;
import org.dustyroom.notes.support.scenario.ScenarioStep;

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

    protected final ScenarioStep<InkSession> stroke(String fixture) {
        return session -> resources.json("ink/strokes/" + fixture, PenStroke.class).stroke(session.getNotebook());
    }

    protected final ScenarioStep<InkSession> gesture(String fixture) {
        return session -> {
            PenStroke stroke = resources.json("ink/strokes/" + fixture, PenStroke.class);
            session.getNotebook().beginGesture();
            try {
                stroke.stroke(session.getNotebook());
            } finally {
                session.getNotebook().finishGesture();
            }
        };
    }

    protected final ScenarioStep<InkSession> drawDot(String fixture) {
        return session -> resources.json("ink/strokes/" + fixture, Dot.class).draw(session.getNotebook());
    }

    protected final ScenarioStep<InkSession> inkMatches(String state) {
        return session -> expected(state).assertMatches(session.getNotebook().getPage(), state);
    }

    protected final ScenarioStep<InkSession> compositeMatches(String state) {
        return session -> expected(state).assertMatches(ImageIO.read(session.getFile().toFile()), state);
    }

    private InkPixels expected(String state) throws IOException {
        return resources.json("ink/expected/" + state + ".json", InkPixels.class);
    }

    protected final ScenarioStep<InkSession> pageEvicted(int index) {
        return session -> assertNull(session.getNotebook().cachedPage(index));
    }

    protected final ScenarioStep<InkSession> selectPage(int index) {
        return session -> session.getNotebook().select(index);
    }

    protected final ScenarioStep<InkSession> closeInkNotebook() {
        return this::closeSessionNotebook;
    }

    private void closeSessionNotebook(InkSession session) {
        if (session.getNotebook() != null) {
            closeNotebook(session.getNotebook());
            session.setNotebook(null);
        }
    }

    protected final ScenarioStep<InkSession> reopenInkNotebook() {
        return session -> {
            closeSessionNotebook(session);
            session.setNotebook(openNotebook(session.getFile()));
        };
    }
}
