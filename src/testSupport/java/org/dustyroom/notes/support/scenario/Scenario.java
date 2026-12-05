package org.dustyroom.notes.support.scenario;

import java.util.ArrayList;
import java.util.List;

public final class Scenario<C> {
    private final ScenarioFactory<C> factory;
    private final List<ScenarioStep<C>> steps = new ArrayList<>();

    private Scenario(ScenarioFactory<C> factory) {
        this.factory = factory;
    }

    public static <C> Scenario<C> start(ScenarioFactory<C> factory) {
        return new Scenario<>(factory);
    }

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
