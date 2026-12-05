package org.dustyroom.notes.support.scenario;

import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor(staticName = "start")
public final class Scenario<C> {
    private final ScenarioFactory<C> factory;
    private final List<ScenarioStep<C>> steps = new ArrayList<>();

    public Scenario<C> then(ScenarioStep<C> action) {
        steps.add(action);
        return this;
    }

    public Scenario<C> thenAssert(ScenarioStep<C> check) {
        return then(check);
    }

    public void execute() throws Exception {
        C context = factory.create();
        for (ScenarioStep<C> step : steps) {
            step.run(context);
        }
    }
}
