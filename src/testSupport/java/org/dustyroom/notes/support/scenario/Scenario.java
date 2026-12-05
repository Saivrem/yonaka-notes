package org.dustyroom.notes.support.scenario;

import java.util.ArrayList;
import java.util.List;

public final class Scenario<C> {
    @FunctionalInterface
    public interface Factory<C> {
        C create() throws Exception;
    }

    @FunctionalInterface
    public interface Step<C> {
        void run(C context) throws Exception;
    }

    private final Factory<C> factory;
    private final List<Step<C>> steps = new ArrayList<>();

    private Scenario(Factory<C> factory) {
        this.factory = factory;
    }

    public static <C> Scenario<C> start(Factory<C> factory) {
        return new Scenario<>(factory);
    }

    public Scenario<C> then(Step<C> action) {
        steps.add(action);
        return this;
    }

    public Scenario<C> thenAssert(Step<C> check) {
        return then(check);
    }

    public void execute() throws Exception {
        C context = factory.create();
        for (Step<C> step : steps) {
            step.run(context);
        }
    }
}
