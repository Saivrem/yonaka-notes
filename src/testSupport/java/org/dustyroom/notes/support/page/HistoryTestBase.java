package org.dustyroom.notes.support.page;

import org.dustyroom.notes.support.scenario.Scenario;
import org.dustyroom.notes.support.scenario.ScenarioStep;

import static org.junit.jupiter.api.Assertions.assertNull;

public abstract class HistoryTestBase extends PageTestBase {
    protected final Scenario<PageFixture> history(String name) {
        return Scenario.start(() -> pages("history/" + name));
    }

    protected static ScenarioStep<PageFixture> markAndAdvance(String stroke, int pages) {
        return session -> {
            for (int index = 0; index < pages; index++) {
                session.draw(stroke);
                session.getBook().append();
            }
        };
    }

    protected static ScenarioStep<PageFixture> undoFromPage(int page) {
        return session -> {
            session.getBook().select(page);
            session.undo();
        };
    }

    protected static ScenarioStep<PageFixture> evicted(int index) {
        return session -> assertNull(session.getBook().cachedPage(index));
    }

    protected static ScenarioStep<PageFixture> checkpoint(String name) {
        return session -> session.assertCheckpoint(name);
    }
}
